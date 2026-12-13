package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.dblife.app.R
import com.dblife.app.ui.theme.PixelColors

/** Icono del catálogo cerrado de misiones. [key] es el `iconKey` guardado. */
data class MissionIconDef(val key: String, val label: String)

/** Catálogo cerrado de iconos de misión (Fase 1). Claves estables en Room. */
val MissionIconCatalog: List<MissionIconDef> = listOf(
    MissionIconDef("leaf", "Hoja"),
    MissionIconDef("water", "Agua"),
    MissionIconDef("book", "Libro"),
    MissionIconDef("walk", "Paseo"),
    MissionIconDef("heart", "Corazón"),
    MissionIconDef("star", "Estrella"),
    MissionIconDef("sun", "Sol"),
    MissionIconDef("moon", "Luna"),
)

fun missionIconLabel(iconKey: String): String =
    MissionIconCatalog.firstOrNull { it.key == iconKey }?.label ?: "Estrella"

// ---------------------------------------------------------------------------
// Ayudas de dibujo suave (fracciones 0..1 del lienzo).
// ---------------------------------------------------------------------------

private fun DrawScope.rr(
    x: Float, y: Float, w: Float, h: Float, r: Float, color: Color,
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * x, size.height * y),
        size = Size(size.width * w, size.height * h),
        cornerRadius = CornerRadius(size.width * r, size.height * r),
    )
}

private fun DrawScope.rrStroke(
    x: Float, y: Float, w: Float, h: Float, r: Float, color: Color, strokeW: Float,
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * x, size.height * y),
        size = Size(size.width * w, size.height * h),
        cornerRadius = CornerRadius(size.width * r, size.height * r),
        style = Stroke(width = size.width * strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.circleAt(cx: Float, cy: Float, r: Float, color: Color) {
    drawCircle(color, radius = size.width * r, center = Offset(size.width * cx, size.height * cy))
}

private fun DrawScope.line(
    x1: Float, y1: Float, x2: Float, y2: Float, color: Color, strokeW: Float,
) {
    drawLine(
        color = color,
        start = Offset(size.width * x1, size.height * y1),
        end = Offset(size.width * x2, size.height * y2),
        strokeWidth = size.width * strokeW,
        cap = StrokeCap.Round,
    )
}

/**
 * Media luna creciente como UN único path: el arco exterior del círculo
 * principal entre las dos intersecciones con el círculo de corte, y de vuelta
 * por el arco interior del círculo de corte. Nada de dos círculos solapados
 * con regla par-impar (eso dibujaba la parte del círculo de corte que queda
 * fuera del principal y parecía un eclipse).
 *
 * @param centerX/@param centerY centro del círculo principal, en píxeles.
 * @param radius radio del círculo principal, en píxeles.
 * @param cutDx/@param cutDy desplazamiento del centro del círculo de corte
 *        respecto al principal, en píxeles.
 * @param cutRadius radio del círculo de corte, en píxeles.
 */
internal fun crescentPathPx(
    centerX: Float,
    centerY: Float,
    radius: Float,
    cutDx: Float,
    cutDy: Float,
    cutRadius: Float,
): Path {
    val cutCx = centerX + cutDx
    val cutCy = centerY + cutDy
    val dist = kotlin.math.sqrt(cutDx * cutDx + cutDy * cutDy).coerceAtLeast(0.001f)
    // Punto de la línea de centros a distancia a del centro principal y
    // semidistancia h entre las dos intersecciones de ambos círculos.
    val a = (radius * radius - cutRadius * cutRadius + dist * dist) / (2f * dist)
    val h = kotlin.math.sqrt((radius * radius - a * a).coerceAtLeast(0f))
    val ux = cutDx / dist
    val uy = cutDy / dist
    val baseX = centerX + a * ux
    val baseY = centerY + a * uy
    // Perpendicular a la línea de centros: las dos intersecciones.
    val upperX = baseX - h * uy
    val upperY = baseY + h * ux
    val lowerX = baseX + h * uy
    val lowerY = baseY - h * ux
    // La primera debe ser la intersección superior (menor y).
    val topX = if (upperY <= lowerY) upperX else lowerX
    val topY = if (upperY <= lowerY) upperY else lowerY
    val bottomX = if (upperY <= lowerY) lowerX else upperX
    val bottomY = if (upperY <= lowerY) lowerY else upperY

    fun angleDeg(px: Float, py: Float, cx: Float, cy: Float): Float =
        (kotlin.math.atan2(py - cy, px - cx) * 180f / Math.PI.toFloat())
    fun clockwiseDelta(from: Float, to: Float): Float {
        var delta = (to - from) % 360f
        if (delta < 0f) delta += 360f
        return delta
    }

    val outerStart = angleDeg(topX, topY, centerX, centerY)
    val outerEnd = angleDeg(bottomX, bottomY, centerX, centerY)
    // Arco exterior por la izquierda (el largo, en sentido antihorario).
    val outerSweep = clockwiseDelta(outerStart, outerEnd) - 360f
    val innerStart = angleDeg(bottomX, bottomY, cutCx, cutCy)
    val innerEnd = angleDeg(topX, topY, cutCx, cutCy)
    // Arco interior de vuelta por la izquierda del círculo de corte.
    val innerSweep = clockwiseDelta(innerStart, innerEnd)

    return Path().apply {
        moveTo(topX, topY)
        arcTo(
            Rect(centerX - radius, centerY - radius, centerX + radius, centerY + radius),
            outerStart, outerSweep, false,
        )
        arcTo(
            Rect(cutCx - cutRadius, cutCy - cutRadius, cutCx + cutRadius, cutCy + cutRadius),
            innerStart, innerSweep, false,
        )
        close()
    }
}

/** Media luna creciente (un único path, sin solapes tipo eclipse). */
private fun DrawScope.crescent(cx: Float, cy: Float, r: Float, color: Color, cutDx: Float, cutDy: Float, cutR: Float) {
    val path = crescentPathPx(
        centerX = size.width * cx,
        centerY = size.height * cy,
        radius = size.width * r,
        cutDx = size.width * cutDx,
        cutDy = size.height * cutDy,
        cutRadius = size.width * cutR,
    )
    drawPath(path, color)
}

private fun DrawScope.starAt(cx: Float, cy: Float, r: Float, color: Color) {
    val pts = listOf(
        0.50f to 0.06f, 0.62f to 0.36f, 0.94f to 0.38f, 0.68f to 0.58f, 0.78f to 0.90f,
        0.50f to 0.70f, 0.22f to 0.90f, 0.32f to 0.58f, 0.06f to 0.38f, 0.38f to 0.36f,
    )
    val path = Path().apply {
        pts.forEachIndexed { i, (px, py) ->
            val ox = cx + (px - 0.5f) * r * 2f
            val oy = cy + (py - 0.5f) * r * 2f
            if (i == 0) moveTo(size.width * ox, size.height * oy)
            else lineTo(size.width * ox, size.height * oy)
        }
        close()
    }
    drawPath(path, color, style = Stroke(width = size.width * r * 0.08f, join = StrokeJoin.Round))
    drawPath(path, color)
}

/** Corazón suave con curvas Bézier, centrado en el lienzo. */
private fun DrawScope.heartPath(cx: Float, cy: Float, wFrac: Float, hFrac: Float): Path {
    val left = (cx - wFrac / 2f) * size.width
    val top = (cy - hFrac / 2f) * size.height
    val right = (cx + wFrac / 2f) * size.width
    val bottom = (cy + hFrac / 2f) * size.height
    val midX = (left + right) / 2f
    return Path().apply {
        moveTo(midX, bottom)
        cubicTo(left * 0.98f, top + (bottom - top) * 0.62f, left, top + (bottom - top) * 0.28f, left + (right - left) * 0.22f, top + (bottom - top) * 0.10f)
        cubicTo(left + (right - left) * 0.34f, top - (bottom - top) * 0.02f, midX - (right - left) * 0.06f, top + (bottom - top) * 0.08f, midX, top + (bottom - top) * 0.30f)
        cubicTo(midX + (right - left) * 0.06f, top + (bottom - top) * 0.08f, right - (right - left) * 0.34f, top - (bottom - top) * 0.02f, right - (right - left) * 0.22f, top + (bottom - top) * 0.10f)
        cubicTo(right, top + (bottom - top) * 0.28f, right * 1.02f, top + (bottom - top) * 0.62f, midX, bottom)
        close()
    }
}

// ---------------------------------------------------------------------------
// Iconos de misión.
// ---------------------------------------------------------------------------

/** Icono suave de una misión. Clave desconocida: estrella dorada. */
@Composable
fun PixelMissionIcon(iconKey: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        when (iconKey) {
            "leaf" -> {
                val leaf = Path().apply {
                    moveTo(size.width * 0.84f, size.height * 0.14f)
                    cubicTo(size.width * 0.46f, size.height * 0.12f, size.width * 0.17f, size.height * 0.34f, size.width * 0.17f, size.height * 0.68f)
                    cubicTo(size.width * 0.17f, size.height * 0.80f, size.width * 0.23f, size.height * 0.85f, size.width * 0.36f, size.height * 0.84f)
                    cubicTo(size.width * 0.68f, size.height * 0.82f, size.width * 0.86f, size.height * 0.56f, size.width * 0.84f, size.height * 0.14f)
                    close()
                }
                drawPath(leaf, PixelColors.GrassDark)
                line(0.27f, 0.75f, 0.72f, 0.28f, PixelColors.Cream, 0.055f)
                line(0.27f, 0.75f, 0.15f, 0.89f, PixelColors.SoilDark, 0.06f)
            }
            "water" -> {
                val drop = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.07f)
                    cubicTo(size.width * 0.50f, size.height * 0.07f, size.width * 0.22f, size.height * 0.44f, size.width * 0.22f, size.height * 0.62f)
                    cubicTo(size.width * 0.22f, size.height * 0.82f, size.width * 0.35f, size.height * 0.93f, size.width * 0.50f, size.height * 0.93f)
                    cubicTo(size.width * 0.65f, size.height * 0.93f, size.width * 0.78f, size.height * 0.82f, size.width * 0.78f, size.height * 0.62f)
                    cubicTo(size.width * 0.78f, size.height * 0.44f, size.width * 0.50f, size.height * 0.07f, size.width * 0.50f, size.height * 0.07f)
                    close()
                }
                drawPath(drop, Color(0xFF2E86DE))
                withTransform({ rotate(-24f, Offset(size.width * 0.40f, size.height * 0.62f)) }) {
                    drawOval(
                        PixelColors.Cream.copy(alpha = 0.75f),
                        topLeft = Offset(size.width * 0.34f, size.height * 0.52f),
                        size = Size(size.width * 0.11f, size.height * 0.24f),
                    )
                }
            }
            "book" -> {
                rr(0.13f, 0.18f, 0.74f, 0.64f, 0.09f, PixelColors.Roof)
                rr(0.21f, 0.26f, 0.58f, 0.49f, 0.06f, PixelColors.Cream)
                line(0.50f, 0.28f, 0.50f, 0.73f, PixelColors.WoodPale, 0.045f)
                listOf(0.38f, 0.50f, 0.62f).forEach { y ->
                    line(0.29f, y, 0.43f, y, PixelColors.TextMuted, 0.04f)
                    line(0.57f, y, 0.71f, y, PixelColors.TextMuted, 0.04f)
                }
            }
            "walk" -> {
                // Persona paseando: cabeza, tronco inclinado, brazos y zancada.
                val ink = PixelColors.WoodDark
                circleAt(0.64f, 0.17f, 0.095f, PixelColors.Skin)
                drawArc(
                    color = PixelColors.HairBrown,
                    startAngle = 180f, sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.545f, size.height * 0.075f),
                    size = Size(size.width * 0.19f, size.height * 0.19f),
                    style = Stroke(width = size.width * 0.07f, cap = StrokeCap.Round),
                )
                line(0.60f, 0.27f, 0.47f, 0.52f, PixelColors.ShirtTeal, 0.11f)
                line(0.56f, 0.35f, 0.38f, 0.50f, ink, 0.075f)
                line(0.56f, 0.35f, 0.72f, 0.46f, ink, 0.075f)
                line(0.47f, 0.52f, 0.30f, 0.72f, ink, 0.085f)
                line(0.30f, 0.72f, 0.24f, 0.84f, ink, 0.085f)
                line(0.47f, 0.52f, 0.62f, 0.68f, ink, 0.085f)
                line(0.62f, 0.68f, 0.82f, 0.74f, ink, 0.085f)
            }
            "heart" -> drawPath(heartPath(0.5f, 0.52f, 0.78f, 0.72f), PixelColors.HeartRed)
            "star" -> starAt(0.5f, 0.5f, 0.42f, PixelColors.CoinGold)
            "sun" -> {
                for (i in 0 until 8) {
                    val a = (Math.PI * i / 4.0).toFloat()
                    val cos = kotlin.math.cos(a)
                    val sin = kotlin.math.sin(a)
                    line(
                        0.5f + cos * 0.29f, 0.5f + sin * 0.29f,
                        0.5f + cos * 0.43f, 0.5f + sin * 0.43f,
                        PixelColors.CoinDark, 0.065f,
                    )
                }
                circleAt(0.5f, 0.5f, 0.235f, PixelColors.CoinGold)
                circleAt(0.5f, 0.5f, 0.16f, PixelColors.CoinLight)
            }
            "moon" -> {
                crescent(0.46f, 0.52f, 0.34f, Color(0xFFF2C94C), cutDx = 0.15f, cutDy = -0.08f, cutR = 0.27f)
            }
            else -> starAt(0.5f, 0.5f, 0.42f, PixelColors.CoinGold)
        }
    }
}

// ---------------------------------------------------------------------------
// Iconos de tienda.
// ---------------------------------------------------------------------------

/**
 * Tinte (token del tema) del icono de librería de cada objeto sustituido:
 * el color que ya dominaba en el dibujo propio de esa clave.
 */
private fun shopLibraryTint(iconKey: String): Color = when (iconKey) {
    "shield" -> PixelColors.CoinDark
    "hourglass" -> PixelColors.WoodDark
    "coffee" -> PixelColors.Roof
    "mystery_seed" -> PixelColors.GrassDark
    "streak_umbrella" -> PixelColors.ShirtTeal
    "life_flask" -> PixelColors.HeartRed
    "camping_day" -> PixelColors.Roof
    "dice" -> PixelColors.ShopPurpleDark
    "backpack" -> PixelColors.GrassDark
    else -> PixelColors.Ink
}

/**
 * Icono suave de un objeto del mercado (clave del `ShopCatalog` o
 * `flower_pot`). Clave desconocida: escudo azul por defecto.
 *
 * Los objetos con equivalente directo en la librería (Material Symbols,
 * drawables locales `ic_shield`, `ic_hourglass`, `ic_coffee`, `ic_seed`,
 * `ic_umbrella`, `ic_flask`, `ic_tent`, `ic_dice`, `ic_backpack`) se dibujan
 * con `Icon(painterResource(...))` en el MISMO hueco (misma clave, mismo
 * tamaño y loseta del llamante); el resto sigue con vectorial propio.
 */
@Composable
fun PixelShopIcon(iconKey: String, modifier: Modifier = Modifier) {
    val libraryIcon = when (iconKey) {
        "shield" -> R.drawable.ic_shield
        "hourglass" -> R.drawable.ic_hourglass
        "coffee" -> R.drawable.ic_coffee
        "mystery_seed" -> R.drawable.ic_seed
        "streak_umbrella" -> R.drawable.ic_umbrella
        "life_flask" -> R.drawable.ic_flask
        "camping_day" -> R.drawable.ic_tent
        "dice" -> R.drawable.ic_dice
        "backpack" -> R.drawable.ic_backpack
        else -> null
    }
    if (libraryIcon != null) {
        Icon(
            painter = painterResource(libraryIcon),
            contentDescription = null,
            tint = shopLibraryTint(iconKey),
            modifier = modifier,
        )
        return
    }
    Canvas(modifier = modifier) {
        when (iconKey) {
            "dice" -> {
                rr(0.14f, 0.14f, 0.72f, 0.72f, 0.16f, Color(0xFFFFFBF2))
                rrStroke(0.14f, 0.14f, 0.72f, 0.72f, 0.16f, PixelColors.Ink, 0.055f)
                val dot = PixelColors.ShopPurpleDark
                circleAt(0.32f, 0.32f, 0.075f, dot)
                circleAt(0.68f, 0.32f, 0.075f, dot)
                circleAt(0.50f, 0.50f, 0.075f, PixelColors.HeartRed)
                circleAt(0.32f, 0.68f, 0.075f, dot)
                circleAt(0.68f, 0.68f, 0.075f, dot)
            }
            "hourglass" -> {
                rr(0.18f, 0.10f, 0.64f, 0.13f, 0.05f, PixelColors.WoodMid)
                rr(0.18f, 0.79f, 0.64f, 0.13f, 0.05f, PixelColors.WoodMid)
                val glass = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.24f)
                    lineTo(size.width * 0.72f, size.height * 0.24f)
                    cubicTo(size.width * 0.66f, size.height * 0.42f, size.width * 0.58f, size.height * 0.47f, size.width * 0.57f, size.height * 0.52f)
                    cubicTo(size.width * 0.58f, size.height * 0.58f, size.width * 0.66f, size.height * 0.63f, size.width * 0.72f, size.height * 0.78f)
                    lineTo(size.width * 0.28f, size.height * 0.78f)
                    cubicTo(size.width * 0.34f, size.height * 0.63f, size.width * 0.42f, size.height * 0.58f, size.width * 0.43f, size.height * 0.52f)
                    cubicTo(size.width * 0.42f, size.height * 0.47f, size.width * 0.34f, size.height * 0.42f, size.width * 0.28f, size.height * 0.24f)
                    close()
                }
                drawPath(glass, Color(0xFFFFF1C9))
                drawPath(glass, PixelColors.WoodDark, style = Stroke(width = size.width * 0.035f, join = StrokeJoin.Round))
                // Arena: montón superior/inferior y chorro central.
                val sandTop = Path().apply {
                    moveTo(size.width * 0.32f, size.height * 0.27f)
                    lineTo(size.width * 0.68f, size.height * 0.27f)
                    cubicTo(size.width * 0.60f, size.height * 0.42f, size.width * 0.54f, size.height * 0.47f, size.width * 0.50f, size.height * 0.50f)
                    cubicTo(size.width * 0.46f, size.height * 0.47f, size.width * 0.40f, size.height * 0.42f, size.width * 0.32f, size.height * 0.27f)
                    close()
                }
                drawPath(sandTop, PixelColors.CoinGold)
                line(0.50f, 0.50f, 0.50f, 0.66f, PixelColors.CoinDark, 0.045f)
                val sandBottom = Path().apply {
                    moveTo(size.width * 0.34f, size.height * 0.78f)
                    cubicTo(size.width * 0.44f, size.height * 0.64f, size.width * 0.56f, size.height * 0.64f, size.width * 0.66f, size.height * 0.78f)
                    close()
                }
                drawPath(sandBottom, PixelColors.CoinGold)
            }
            "coffee" -> {
                // Vapor con curvas.
                listOf(0.38f, 0.58f).forEach { x ->
                    val steam = Path().apply {
                        moveTo(size.width * x, size.height * 0.30f)
                        cubicTo(size.width * (x - 0.07f), size.height * 0.24f, size.width * (x + 0.07f), size.height * 0.19f, size.width * x, size.height * 0.12f)
                    }
                    drawPath(
                        steam, PixelColors.TextMuted.copy(alpha = 0.8f),
                        style = Stroke(width = size.width * 0.045f, cap = StrokeCap.Round),
                    )
                }
                // Asa.
                drawArc(
                    color = PixelColors.Roof,
                    startAngle = -70f, sweepAngle = 170f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.60f, size.height * 0.40f),
                    size = Size(size.width * 0.28f, size.height * 0.30f),
                    style = Stroke(width = size.width * 0.07f, cap = StrokeCap.Round),
                )
                // Taza.
                val cup = Path().apply {
                    moveTo(size.width * 0.20f, size.height * 0.38f)
                    lineTo(size.width * 0.74f, size.height * 0.38f)
                    cubicTo(size.width * 0.72f, size.height * 0.62f, size.width * 0.64f, size.height * 0.74f, size.width * 0.56f, size.height * 0.76f)
                    lineTo(size.width * 0.38f, size.height * 0.76f)
                    cubicTo(size.width * 0.30f, size.height * 0.74f, size.width * 0.22f, size.height * 0.62f, size.width * 0.20f, size.height * 0.38f)
                    close()
                }
                drawPath(cup, PixelColors.Roof)
                drawOval(
                    Color(0xFF6B3F22),
                    topLeft = Offset(size.width * 0.23f, size.height * 0.34f),
                    size = Size(size.width * 0.48f, size.height * 0.10f),
                )
                // Platillo.
                drawOval(
                    PixelColors.WoodLight,
                    topLeft = Offset(size.width * 0.18f, size.height * 0.78f),
                    size = Size(size.width * 0.58f, size.height * 0.10f),
                )
            }
            "light_boots" -> {
                val boot = Path().apply {
                    moveTo(size.width * 0.30f, size.height * 0.12f)
                    lineTo(size.width * 0.58f, size.height * 0.12f)
                    cubicTo(size.width * 0.58f, size.height * 0.40f, size.width * 0.60f, size.height * 0.56f, size.width * 0.70f, size.height * 0.64f)
                    cubicTo(size.width * 0.84f, size.height * 0.71f, size.width * 0.90f, size.height * 0.74f, size.width * 0.90f, size.height * 0.82f)
                    lineTo(size.width * 0.30f, size.height * 0.82f)
                    close()
                }
                drawPath(boot, Color(0xFF2A9D8F))
                // Suela oscura y puño claro.
                val sole = Path().apply {
                    moveTo(size.width * 0.30f, size.height * 0.74f)
                    lineTo(size.width * 0.90f, size.height * 0.74f)
                    cubicTo(size.width * 0.90f, size.height * 0.80f, size.width * 0.88f, size.height * 0.84f, size.width * 0.83f, size.height * 0.85f)
                    lineTo(size.width * 0.34f, size.height * 0.85f)
                    cubicTo(size.width * 0.31f, size.height * 0.85f, size.width * 0.30f, size.height * 0.80f, size.width * 0.30f, size.height * 0.74f)
                    close()
                }
                drawPath(sole, PixelColors.BootsDark)
                rr(0.30f, 0.12f, 0.28f, 0.13f, 0.04f, Color(0xFF7FD1C5))
                // Cordones.
                listOf(0.34f, 0.45f, 0.56f).forEach { y ->
                    line(0.36f, y, 0.52f, y + 0.05f, PixelColors.Cream, 0.04f)
                }
            }
            "mystery_seed" -> {
                // Tiesto de tierra.
                val pot = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.56f)
                    lineTo(size.width * 0.72f, size.height * 0.56f)
                    cubicTo(size.width * 0.70f, size.height * 0.74f, size.width * 0.65f, size.height * 0.84f, size.width * 0.58f, size.height * 0.86f)
                    lineTo(size.width * 0.42f, size.height * 0.86f)
                    cubicTo(size.width * 0.35f, size.height * 0.84f, size.width * 0.30f, size.height * 0.74f, size.width * 0.28f, size.height * 0.56f)
                    close()
                }
                drawPath(pot, PixelColors.Soil)
                rr(0.24f, 0.50f, 0.52f, 0.12f, 0.05f, Color(0xFFA86A3B))
                drawOval(
                    PixelColors.SoilDark,
                    topLeft = Offset(size.width * 0.30f, size.height * 0.50f),
                    size = Size(size.width * 0.40f, size.height * 0.09f),
                )
                // Brote: tallo y dos hojas.
                val stem = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.52f)
                    cubicTo(size.width * 0.50f, size.height * 0.40f, size.width * 0.48f, size.height * 0.34f, size.width * 0.50f, size.height * 0.28f)
                }
                drawPath(stem, PixelColors.GrassDark, style = Stroke(width = size.width * 0.05f, cap = StrokeCap.Round))
                withTransform({ rotate(-32f, Offset(size.width * 0.36f, size.height * 0.28f)) }) {
                    drawOval(
                        PixelColors.Grass,
                        topLeft = Offset(size.width * 0.22f, size.height * 0.20f),
                        size = Size(size.width * 0.28f, size.height * 0.15f),
                    )
                }
                withTransform({ rotate(32f, Offset(size.width * 0.64f, size.height * 0.28f)) }) {
                    drawOval(
                        PixelColors.GrassDark,
                        topLeft = Offset(size.width * 0.50f, size.height * 0.20f),
                        size = Size(size.width * 0.28f, size.height * 0.15f),
                    )
                }
                circleAt(0.50f, 0.24f, 0.055f, PixelColors.GrassDark)
            }
            "shield" -> {
                val shield = Path().apply {
                    moveTo(size.width * 0.24f, size.height * 0.14f)
                    cubicTo(size.width * 0.38f, size.height * 0.22f, size.width * 0.62f, size.height * 0.22f, size.width * 0.76f, size.height * 0.14f)
                    cubicTo(size.width * 0.76f, size.height * 0.44f, size.width * 0.74f, size.height * 0.68f, size.width * 0.50f, size.height * 0.90f)
                    cubicTo(size.width * 0.26f, size.height * 0.68f, size.width * 0.24f, size.height * 0.44f, size.width * 0.24f, size.height * 0.14f)
                    close()
                }
                drawPath(shield, PixelColors.CoinDark)
                val inner = Path().apply {
                    moveTo(size.width * 0.31f, size.height * 0.21f)
                    cubicTo(size.width * 0.42f, size.height * 0.27f, size.width * 0.58f, size.height * 0.27f, size.width * 0.69f, size.height * 0.21f)
                    cubicTo(size.width * 0.69f, size.height * 0.44f, size.width * 0.67f, size.height * 0.63f, size.width * 0.50f, size.height * 0.80f)
                    cubicTo(size.width * 0.33f, size.height * 0.63f, size.width * 0.31f, size.height * 0.44f, size.width * 0.31f, size.height * 0.21f)
                    close()
                }
                drawPath(inner, Color(0xFF6FA8DC))
                // Brillo y estrella central.
                withTransform({ rotate(-18f, Offset(size.width * 0.40f, size.height * 0.40f)) }) {
                    drawOval(
                        Color.White.copy(alpha = 0.55f),
                        topLeft = Offset(size.width * 0.34f, size.height * 0.28f),
                        size = Size(size.width * 0.10f, size.height * 0.26f),
                    )
                }
                starAt(0.50f, 0.50f, 0.15f, PixelColors.CoinLight)
            }
            "streak_umbrella" -> {
                // Mástil con gancho.
                val pole = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.16f)
                    lineTo(size.width * 0.50f, size.height * 0.74f)
                    cubicTo(size.width * 0.50f, size.height * 0.86f, size.width * 0.38f, size.height * 0.88f, size.width * 0.36f, size.height * 0.78f)
                }
                drawPath(pole, PixelColors.WoodDark, style = Stroke(width = size.width * 0.055f, cap = StrokeCap.Round))
                // Cúpula con festón inferior.
                val canopy = Path().apply {
                    moveTo(size.width * 0.10f, size.height * 0.48f)
                    cubicTo(size.width * 0.10f, size.height * 0.22f, size.width * 0.28f, size.height * 0.10f, size.width * 0.50f, size.height * 0.10f)
                    cubicTo(size.width * 0.72f, size.height * 0.10f, size.width * 0.90f, size.height * 0.22f, size.width * 0.90f, size.height * 0.48f)
                    cubicTo(size.width * 0.82f, size.height * 0.40f, size.width * 0.74f, size.height * 0.40f, size.width * 0.70f, size.height * 0.48f)
                    cubicTo(size.width * 0.60f, size.height * 0.40f, size.width * 0.52f, size.height * 0.40f, size.width * 0.50f, size.height * 0.48f)
                    cubicTo(size.width * 0.48f, size.height * 0.40f, size.width * 0.40f, size.height * 0.40f, size.width * 0.30f, size.height * 0.48f)
                    cubicTo(size.width * 0.26f, size.height * 0.40f, size.width * 0.18f, size.height * 0.40f, size.width * 0.10f, size.height * 0.48f)
                    close()
                }
                drawPath(canopy, PixelColors.ShirtTeal)
                val panel = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.10f)
                    cubicTo(size.width * 0.42f, size.height * 0.24f, size.width * 0.40f, size.height * 0.36f, size.width * 0.40f, size.height * 0.46f)
                    cubicTo(size.width * 0.46f, size.height * 0.41f, size.width * 0.54f, size.height * 0.41f, size.width * 0.60f, size.height * 0.46f)
                    cubicTo(size.width * 0.60f, size.height * 0.36f, size.width * 0.58f, size.height * 0.24f, size.width * 0.50f, size.height * 0.10f)
                    close()
                }
                drawPath(panel, Color(0xFF7FD1C5))
                line(0.50f, 0.10f, 0.50f, 0.06f, PixelColors.WoodDark, 0.05f)
                circleAt(0.50f, 0.48f, 0.045f, PixelColors.WoodDark)
            }
            "life_flask" -> {
                rr(0.41f, 0.08f, 0.18f, 0.13f, 0.04f, Color(0xFFD9A05B))
                rr(0.39f, 0.20f, 0.22f, 0.20f, 0.05f, Color(0xFFA8E6D5))
                circleAt(0.50f, 0.64f, 0.29f, Color(0xFFA8E6D5))
                // Líquido rojo con superficie ondulada.
                val liquid = Path().apply {
                    moveTo(size.width * 0.23f, size.height * 0.58f)
                    cubicTo(size.width * 0.34f, size.height * 0.52f, size.width * 0.42f, size.height * 0.63f, size.width * 0.50f, size.height * 0.60f)
                    cubicTo(size.width * 0.58f, size.height * 0.57f, size.width * 0.66f, size.height * 0.52f, size.width * 0.77f, size.height * 0.58f)
                    cubicTo(size.width * 0.78f, size.height * 0.78f, size.width * 0.66f, size.height * 0.93f, size.width * 0.50f, size.height * 0.93f)
                    cubicTo(size.width * 0.34f, size.height * 0.93f, size.width * 0.22f, size.height * 0.78f, size.width * 0.23f, size.height * 0.58f)
                    close()
                }
                drawPath(liquid, PixelColors.HeartRed)
                // Contorno y brillo.
                drawCircle(
                    PixelColors.ShirtDark,
                    radius = size.width * 0.29f,
                    center = Offset(size.width * 0.50f, size.height * 0.64f),
                    style = Stroke(width = size.width * 0.035f),
                )
                withTransform({ rotate(-20f, Offset(size.width * 0.38f, size.height * 0.58f)) }) {
                    drawOval(
                        Color.White.copy(alpha = 0.7f),
                        topLeft = Offset(size.width * 0.33f, size.height * 0.46f),
                        size = Size(size.width * 0.09f, size.height * 0.22f),
                    )
                }
                drawPath(heartPath(0.50f, 0.72f, 0.26f, 0.22f), Color.White.copy(alpha = 0.85f))
            }
            "camping_day" -> {
                // Bandera en la cúspide.
                line(0.50f, 0.08f, 0.50f, 0.20f, PixelColors.WoodDark, 0.04f)
                val flag = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.08f)
                    lineTo(size.width * 0.68f, size.height * 0.13f)
                    lineTo(size.width * 0.50f, size.height * 0.19f)
                    close()
                }
                drawPath(flag, PixelColors.HeartRed)
                // Tienda.
                val tent = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.20f)
                    lineTo(size.width * 0.88f, size.height * 0.82f)
                    lineTo(size.width * 0.12f, size.height * 0.82f)
                    close()
                }
                drawPath(tent, Color(0xFFF2994A))
                val shade = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.20f)
                    lineTo(size.width * 0.88f, size.height * 0.82f)
                    lineTo(size.width * 0.50f, size.height * 0.82f)
                    close()
                }
                drawPath(shade, PixelColors.Roof)
                val door = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.48f)
                    lineTo(size.width * 0.68f, size.height * 0.82f)
                    lineTo(size.width * 0.32f, size.height * 0.82f)
                    close()
                }
                drawPath(door, PixelColors.NightPurpleDark)
                line(0.07f, 0.86f, 0.93f, 0.86f, PixelColors.GrassDark, 0.05f)
            }
            "flower_pot" -> {
                // Flor: cinco pétalos y centro.
                val petalColor = Color(0xFFF27EA9)
                listOf(0f, 72f, 144f, 216f, 288f).forEach { deg ->
                    val a = Math.toRadians(deg.toDouble() - 90.0).toFloat()
                    val px = 0.50f + kotlin.math.cos(a) * 0.14f
                    val py = 0.30f + kotlin.math.sin(a) * 0.14f
                    circleAt(px, py, 0.105f, petalColor)
                }
                circleAt(0.50f, 0.30f, 0.085f, PixelColors.CoinGold)
                // Tallo y hojas.
                line(0.50f, 0.40f, 0.50f, 0.64f, PixelColors.GrassDark, 0.05f)
                withTransform({ rotate(-30f, Offset(size.width * 0.40f, size.height * 0.52f)) }) {
                    drawOval(
                        PixelColors.Grass,
                        topLeft = Offset(size.width * 0.28f, size.height * 0.46f),
                        size = Size(size.width * 0.24f, size.height * 0.12f),
                    )
                }
                withTransform({ rotate(30f, Offset(size.width * 0.60f, size.height * 0.56f)) }) {
                    drawOval(
                        PixelColors.GrassDark,
                        topLeft = Offset(size.width * 0.48f, size.height * 0.50f),
                        size = Size(size.width * 0.24f, size.height * 0.12f),
                    )
                }
                // Maceta de barro con borde.
                val pot = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.66f)
                    lineTo(size.width * 0.72f, size.height * 0.66f)
                    cubicTo(size.width * 0.70f, size.height * 0.82f, size.width * 0.64f, size.height * 0.90f, size.width * 0.56f, size.height * 0.91f)
                    lineTo(size.width * 0.44f, size.height * 0.91f)
                    cubicTo(size.width * 0.36f, size.height * 0.90f, size.width * 0.30f, size.height * 0.82f, size.width * 0.28f, size.height * 0.66f)
                    close()
                }
                drawPath(pot, PixelColors.Roof)
                rr(0.23f, 0.60f, 0.54f, 0.12f, 0.05f, Color(0xFFD2691E))
                circleAt(0.50f, 0.78f, 0.045f, PixelColors.Cream)
            }
            "backpack" -> {
                // Asas de la tapa.
                line(0.36f, 0.20f, 0.36f, 0.10f, PixelColors.WoodDark, 0.05f)
                line(0.64f, 0.20f, 0.64f, 0.10f, PixelColors.WoodDark, 0.05f)
                line(0.36f, 0.10f, 0.64f, 0.10f, PixelColors.WoodDark, 0.05f)
                // Cuerpo con tapa y bolsillo delantero.
                rr(0.22f, 0.18f, 0.56f, 0.70f, 0.10f, Color(0xFF7A9B4E))
                rr(0.22f, 0.18f, 0.56f, 0.30f, 0.10f, Color(0xFF9DBE6B))
                line(0.22f, 0.48f, 0.78f, 0.48f, PixelColors.WoodDark, 0.045f)
                rr(0.34f, 0.54f, 0.32f, 0.26f, 0.06f, Color(0xFFB8543A))
                circleAt(0.50f, 0.62f, 0.045f, PixelColors.CoinGold)
                // Correas laterales.
                line(0.28f, 0.30f, 0.28f, 0.80f, PixelColors.WoodDark, 0.04f)
                line(0.72f, 0.30f, 0.72f, 0.80f, PixelColors.WoodDark, 0.04f)
            }
            "hat" -> {
                // Sombrero de explorador: ala ancha, cúpula baja y banda.
                drawOval(
                    Color(0xFFE8B87A),
                    topLeft = Offset(size.width * 0.08f, size.height * 0.52f),
                    size = Size(size.width * 0.84f, size.height * 0.20f),
                )
                val dome = Path().apply {
                    moveTo(size.width * 0.30f, size.height * 0.60f)
                    cubicTo(size.width * 0.30f, size.height * 0.28f, size.width * 0.42f, size.height * 0.16f, size.width * 0.50f, size.height * 0.16f)
                    cubicTo(size.width * 0.58f, size.height * 0.16f, size.width * 0.70f, size.height * 0.28f, size.width * 0.70f, size.height * 0.60f)
                    close()
                }
                drawPath(dome, Color(0xFFF2C879))
                rr(0.30f, 0.44f, 0.40f, 0.14f, 0.05f, PixelColors.Roof)
                circleAt(0.50f, 0.51f, 0.04f, PixelColors.CoinGold)
            }
            "rogue" -> {
                // Capucha verde de pícaro con la cara asomando.
                val hood = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.08f)
                    cubicTo(size.width * 0.78f, size.height * 0.18f, size.width * 0.86f, size.height * 0.44f, size.width * 0.84f, size.height * 0.74f)
                    lineTo(size.width * 0.66f, size.height * 0.92f)
                    lineTo(size.width * 0.34f, size.height * 0.92f)
                    lineTo(size.width * 0.16f, size.height * 0.74f)
                    cubicTo(size.width * 0.14f, size.height * 0.44f, size.width * 0.22f, size.height * 0.18f, size.width * 0.50f, size.height * 0.08f)
                    close()
                }
                drawPath(hood, Color(0xFF3FA34D))
                circleAt(0.50f, 0.48f, 0.22f, PixelColors.Skin)
                circleAt(0.44f, 0.46f, 0.028f, PixelColors.Ink)
                circleAt(0.56f, 0.46f, 0.028f, PixelColors.Ink)
                val smile = Path().apply {
                    moveTo(size.width * 0.42f, size.height * 0.56f)
                    cubicTo(size.width * 0.47f, size.height * 0.61f, size.width * 0.53f, size.height * 0.61f, size.width * 0.58f, size.height * 0.56f)
                }
                drawPath(smile, PixelColors.Ink, style = Stroke(width = size.width * 0.035f, cap = StrokeCap.Round))
            }
            "knight" -> {
                // Yelmo de caballero con penacho rojo y ranura visera.
                rr(0.28f, 0.24f, 0.44f, 0.60f, 0.16f, Color(0xFFB9C4D6))
                rr(0.28f, 0.24f, 0.44f, 0.22f, 0.10f, Color(0xFFD8E2F0))
                val plume = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.06f)
                    cubicTo(size.width * 0.66f, size.height * 0.10f, size.width * 0.70f, size.height * 0.20f, size.width * 0.64f, size.height * 0.28f)
                    cubicTo(size.width * 0.56f, size.height * 0.22f, size.width * 0.48f, size.height * 0.18f, size.width * 0.42f, size.height * 0.24f)
                    cubicTo(size.width * 0.40f, size.height * 0.12f, size.width * 0.44f, size.height * 0.07f, size.width * 0.50f, size.height * 0.06f)
                    close()
                }
                drawPath(plume, PixelColors.HeartRed)
                rr(0.36f, 0.46f, 0.28f, 0.08f, 0.03f, PixelColors.Ink)
                line(0.50f, 0.56f, 0.50f, 0.76f, PixelColors.TextMuted, 0.045f)
                circleAt(0.50f, 0.76f, 0.04f, PixelColors.CoinGold)
            }
            "barbarian" -> {
                // Casco de bárbaro con cuernos y banda de piel.
                val hornLeft = Path().apply {
                    moveTo(size.width * 0.30f, size.height * 0.34f)
                    cubicTo(size.width * 0.16f, size.height * 0.30f, size.width * 0.10f, size.height * 0.20f, size.width * 0.10f, size.height * 0.10f)
                    cubicTo(size.width * 0.20f, size.height * 0.16f, size.width * 0.30f, size.height * 0.16f, size.width * 0.36f, size.height * 0.24f)
                    close()
                }
                drawPath(hornLeft, PixelColors.WoodLight)
                val hornRight = Path().apply {
                    moveTo(size.width * 0.70f, size.height * 0.34f)
                    cubicTo(size.width * 0.84f, size.height * 0.30f, size.width * 0.90f, size.height * 0.20f, size.width * 0.90f, size.height * 0.10f)
                    cubicTo(size.width * 0.80f, size.height * 0.16f, size.width * 0.70f, size.height * 0.16f, size.width * 0.64f, size.height * 0.24f)
                    close()
                }
                drawPath(hornRight, PixelColors.WoodLight)
                val dome = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.62f)
                    cubicTo(size.width * 0.28f, size.height * 0.28f, size.width * 0.40f, size.height * 0.18f, size.width * 0.50f, size.height * 0.18f)
                    cubicTo(size.width * 0.60f, size.height * 0.18f, size.width * 0.72f, size.height * 0.28f, size.width * 0.72f, size.height * 0.62f)
                    close()
                }
                drawPath(dome, Color(0xFF8B5A2B))
                rr(0.28f, 0.48f, 0.44f, 0.14f, 0.05f, Color(0xFFB8543A))
                circleAt(0.42f, 0.55f, 0.035f, PixelColors.CoinGold)
                circleAt(0.58f, 0.55f, 0.035f, PixelColors.CoinGold)
                rr(0.36f, 0.70f, 0.28f, 0.20f, 0.06f, PixelColors.Skin)
            }
            "mage" -> {
                // Sombrero picudo de mago con estrella y ala morada.
                val cone = Path().apply {
                    moveTo(size.width * 0.34f, size.height * 0.62f)
                    cubicTo(size.width * 0.42f, size.height * 0.34f, size.width * 0.54f, size.height * 0.20f, size.width * 0.70f, size.height * 0.10f)
                    cubicTo(size.width * 0.66f, size.height * 0.30f, size.width * 0.64f, size.height * 0.46f, size.width * 0.68f, size.height * 0.62f)
                    close()
                }
                drawPath(cone, PixelColors.ShopPurpleTop)
                drawOval(
                    PixelColors.ShopPurpleDark,
                    topLeft = Offset(size.width * 0.16f, size.height * 0.58f),
                    size = Size(size.width * 0.68f, size.height * 0.18f),
                )
                starAt(0.52f, 0.40f, 0.09f, PixelColors.CoinLight)
                circleAt(0.64f, 0.24f, 0.035f, PixelColors.CoinGold)
            }
            else -> {
                // Escudo por defecto (misma lectura que «shield»).
                val shield = Path().apply {
                    moveTo(size.width * 0.24f, size.height * 0.14f)
                    cubicTo(size.width * 0.38f, size.height * 0.22f, size.width * 0.62f, size.height * 0.22f, size.width * 0.76f, size.height * 0.14f)
                    cubicTo(size.width * 0.76f, size.height * 0.44f, size.width * 0.74f, size.height * 0.68f, size.width * 0.50f, size.height * 0.90f)
                    cubicTo(size.width * 0.26f, size.height * 0.68f, size.width * 0.24f, size.height * 0.44f, size.width * 0.24f, size.height * 0.14f)
                    close()
                }
                drawPath(shield, Color(0xFF6FA8DC))
                starAt(0.50f, 0.50f, 0.16f, PixelColors.CoinLight)
            }
        }
    }
}

/** Destino de la barra inferior. */
enum class BottomDestination(val label: String) {
    HOME("Inicio"),
    MARKET("Mercado"),
    BLACK_MARKET("Mercado negro"),
}

/**
 * Marca ✓ mínima del kit (mismo trazo redondeado que el resto de la familia):
 * «completada» y «día perfecto» se distinguen también por forma, no solo por
 * color. El llamante decide el color (token del tema).
 */
@Composable
fun PixelCheckIcon(
    modifier: Modifier = Modifier,
    color: Color = PixelColors.GreenDark,
) {
    Canvas(modifier = modifier) {
        val check = Path().apply {
            moveTo(size.width * 0.20f, size.height * 0.54f)
            lineTo(size.width * 0.40f, size.height * 0.74f)
            lineTo(size.width * 0.82f, size.height * 0.28f)
        }
        drawPath(
            check,
            color,
            style = Stroke(
                width = size.width * 0.16f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/**
 * Marca ✕ mínima del kit (misma familia que [PixelCheckIcon]): «día con
 * fallos» se distingue también por forma, no solo por color.
 */
@Composable
fun PixelCrossIcon(
    modifier: Modifier = Modifier,
    color: Color = PixelColors.ErrorRed,
) {
    Canvas(modifier = modifier) {
        val strokeW = size.width * 0.15f
        drawLine(
            color = color,
            start = Offset(size.width * 0.24f, size.height * 0.24f),
            end = Offset(size.width * 0.76f, size.height * 0.76f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.76f, size.height * 0.24f),
            end = Offset(size.width * 0.24f, size.height * 0.76f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

/** Icono suave de la barra inferior (casa, puesto, luna nocturna). */
@Composable
fun PixelBottomIcon(
    destination: BottomDestination,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    // Paleta por tema para la pastilla activa violeta: seleccionado = trazo
    // claro sobre `primary`; sin seleccionar = trazo del tema sobre la barra.
    val scheme = MaterialTheme.colorScheme
    val primary = if (selected) PixelColors.CardWhite else scheme.onSurface
    val accent = if (selected) PixelColors.ShopGold else pixelGoldText()
    val soft = accent
    val doorColor = if (selected) scheme.primary else scheme.surface
    Canvas(modifier = modifier) {
        when (destination) {
            BottomDestination.HOME -> {
                val roof = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.10f)
                    lineTo(size.width * 0.92f, size.height * 0.44f)
                    lineTo(size.width * 0.08f, size.height * 0.44f)
                    close()
                }
                drawPath(roof, accent)
                rr(0.20f, 0.42f, 0.60f, 0.52f, 0.08f, primary)
                rr(0.38f, 0.62f, 0.24f, 0.32f, 0.06f, doorColor)
                circleAt(0.68f, 0.58f, 0.07f, accent)
            }
            BottomDestination.MARKET -> {
                // Toldo festoneado con franjas.
                val awning = Path().apply {
                    moveTo(size.width * 0.08f, size.height * 0.14f)
                    lineTo(size.width * 0.92f, size.height * 0.14f)
                    lineTo(size.width * 0.92f, size.height * 0.38f)
                    cubicTo(size.width * 0.82f, size.height * 0.28f, size.width * 0.74f, size.height * 0.28f, size.width * 0.67f, size.height * 0.38f)
                    cubicTo(size.width * 0.58f, size.height * 0.28f, size.width * 0.50f, size.height * 0.28f, size.width * 0.42f, size.height * 0.38f)
                    cubicTo(size.width * 0.33f, size.height * 0.28f, size.width * 0.26f, size.height * 0.28f, size.width * 0.17f, size.height * 0.38f)
                    cubicTo(size.width * 0.12f, size.height * 0.28f, size.width * 0.08f, size.height * 0.28f, size.width * 0.08f, size.height * 0.38f)
                    close()
                }
                drawPath(awning, accent)
                listOf(0.25f, 0.50f, 0.75f).forEach { x ->
                    line(x, 0.15f, x, 0.35f, primary, 0.07f)
                }
                // Postes, mostrador y mercancía.
                line(0.17f, 0.38f, 0.17f, 0.88f, primary, 0.06f)
                line(0.83f, 0.38f, 0.83f, 0.88f, primary, 0.06f)
                rr(0.12f, 0.66f, 0.76f, 0.24f, 0.07f, primary)
                circleAt(0.38f, 0.58f, 0.08f, soft)
                circleAt(0.52f, 0.54f, 0.08f, accent)
                circleAt(0.66f, 0.58f, 0.08f, soft)
            }
            BottomDestination.BLACK_MARKET -> {
                // Media luna grande con estrella: lectura nocturna inmediata.
                crescent(
                    0.44f, 0.52f, 0.36f,
                    if (selected) PixelColors.CardWhite else accent,
                    cutDx = 0.17f, cutDy = -0.09f, cutR = 0.29f,
                )
                starAt(0.82f, 0.26f, 0.12f, if (selected) PixelColors.ShopGold else scheme.onSurface)
            }
        }
    }
}
