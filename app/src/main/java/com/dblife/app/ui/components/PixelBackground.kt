package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing

/** Escena de fondo «Aldea viva» (Task 3): una variante por pestaña. */
enum class PixelScene {
    /** Plaza del pueblo actual (casitas, colinas, valla, sol/luna). */
    PLAZA,

    /** Mercado: la plaza con puestos de toldo a rayas en la franja baja. */
    MARKET,

    /** Mercado negro: callejón nocturno cerrado, siempre de noche. */
    ALLEY,

    /** Configuración: taller simplificado de formas grandes, para ir bajo velo. */
    WORKSHOP,
}

/**
 * Fondo suave de pueblo/granja pintado con Canvas (sin rejillas pixel):
 * degradado de cielo, sol o luna circulares, nubes de elipses, colinas con
 * curvas Bézier, casitas con paredes redondeadas y tejados trapezoidales,
 * valla de postes redondeados y suelo con brotes.
 *
 * Variantes por [scene] (arte vectorial propio con tokens de `PixelColors`):
 * - [PixelScene.PLAZA]: la escena actual, sin cambio visual.
 * - [PixelScene.MARKET]: la plaza con puestos explícitos en la franja baja
 *   (postes, toldos a dos tonos con scallops, cajas/barriles y banderines).
 * - [PixelScene.ALLEY]: callejón nocturno cerrado siempre (`NightTop→NightLow`
 *   también en tema claro), arco central oscuro, faroles con halo cálido y
 *   siluetas laterales más altas.
 * - [PixelScene.WORKSHOP]: formas grandes simplificadas (muro de madera,
 *   estantería y mesa esquemáticas en tonos apagados), pensada para ir bajo velo.
 *
 * @param dark versión nocturna; `null` (defecto) sigue el tema del sistema.
 *   En [PixelScene.ALLEY] se ignora: la escena es siempre nocturna. El Mercado
 *   negro conserva `dark = true` hasta que lo consuma como ALLEY (Task 5).
 * @param veilAlpha velo sobre la escena (0 = sin velo): rectángulo del color
 *   `background` del tema con este alpha, para atenuar la escena bajo paneles
 *   de cristal (lo decide cada pantalla, p. ej. 0.65 en Configuración).
 */
@Composable
fun PixelBackground(
    modifier: Modifier = Modifier,
    scene: PixelScene = PixelScene.PLAZA,
    dark: Boolean? = null,
    veilAlpha: Float = 0f,
) {
    val darkTheme = when (scene) {
        PixelScene.ALLEY -> true
        else -> dark ?: isSystemInDarkTheme()
    }
    val veilColor = MaterialTheme.colorScheme.background
    Canvas(modifier = modifier) {
        when (scene) {
            PixelScene.PLAZA -> drawPlaza(darkTheme, market = false)
            PixelScene.MARKET -> drawPlaza(darkTheme, market = true)
            PixelScene.ALLEY -> drawAlley()
            PixelScene.WORKSHOP -> drawWorkshop(darkTheme)
        }
        if (veilAlpha > 0f) {
            drawRect(
                color = veilColor.copy(alpha = veilAlpha.coerceIn(0f, 1f)),
                size = size,
            )
        }
    }
}

/** Plaza de pueblo (base de PLAZA y MARKET; en MARKET los puestos sustituyen a valla y brotes). */
private fun DrawScope.drawPlaza(darkTheme: Boolean, market: Boolean) {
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

    if (market) {
        drawMarketStalls()
        return
    }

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

/** Puestos del mercado en la franja baja: dos puestos con toldo y banderines entre ellos. */
private fun DrawScope.drawMarketStalls() {
    val w = size.width
    val h = size.height
    val marginPx = PixelSpacing.ScreenMargin.toPx()
    val baseY = h * 0.985f
    val awningTop = h * 0.72f
    val stallW = w * 0.34f

    drawMarketStall(
        left = marginPx, stallW = stallW, awningTop = awningTop, baseY = baseY,
        awningMain = PixelColors.Roof, awningStripe = PixelColors.Cream,
    )
    drawMarketStall(
        left = w - marginPx - stallW, stallW = stallW, awningTop = awningTop, baseY = baseY,
        awningMain = PixelColors.ShopPurpleTop, awningStripe = PixelColors.Cream,
    )

    // Banderines entre los postes interiores de ambos puestos.
    val leftInner = marginPx + stallW * 0.94f
    val rightInner = w - marginPx - stallW * 0.94f
    drawBunting(
        fromX = leftInner, toX = rightInner,
        topY = awningTop + h * 0.012f, sag = h * 0.045f, flagH = h * 0.028f,
    )
}

/** Un puesto: postes, mostrador con mercancía, caja y barril, y toldo a rayas con scallops. */
private fun DrawScope.drawMarketStall(
    left: Float,
    stallW: Float,
    awningTop: Float,
    baseY: Float,
    awningMain: Color,
    awningStripe: Color,
) {
    val totalH = baseY - awningTop
    val awningBottom = awningTop + totalH * 0.26f
    val postW = stallW * 0.055f

    // Postes de madera tras el mostrador.
    listOf(left + stallW * 0.07f, left + stallW * 0.93f - postW).forEach { x ->
        drawRoundRect(
            PixelColors.WoodDark,
            topLeft = Offset(x, awningBottom - totalH * 0.04f),
            size = Size(postW, baseY - awningBottom + totalH * 0.04f),
            cornerRadius = CornerRadius(postW / 2f, postW / 2f),
        )
    }

    // Mostrador y mercancía encima (fruta del huerto en círculos de color).
    val counterTop = baseY - totalH * 0.34f
    drawRoundRect(
        PixelColors.WoodMid,
        topLeft = Offset(left + stallW * 0.12f, counterTop),
        size = Size(stallW * 0.76f, totalH * 0.10f),
        cornerRadius = CornerRadius(stallW * 0.03f, stallW * 0.03f),
    )
    drawRoundRect(
        PixelColors.WoodLight,
        topLeft = Offset(left + stallW * 0.12f, counterTop + totalH * 0.10f),
        size = Size(stallW * 0.76f, totalH * 0.20f),
        cornerRadius = CornerRadius(stallW * 0.03f, stallW * 0.03f),
    )
    val goods = listOf(PixelColors.CoinGold, PixelColors.Grass, PixelColors.Roof)
    goods.forEachIndexed { i, color ->
        drawCircle(
            color,
            radius = stallW * 0.045f,
            center = Offset(left + stallW * (0.32f + i * 0.18f), counterTop - stallW * 0.04f),
        )
    }

    // Caja de madera a la izquierda y barril a la derecha, en el suelo.
    val crateW = stallW * 0.26f
    val crateH = totalH * 0.18f
    val crateX = left + stallW * 0.10f
    val crateY = baseY - crateH
    drawRoundRect(
        PixelColors.WoodLight,
        topLeft = Offset(crateX, crateY),
        size = Size(crateW, crateH),
        cornerRadius = CornerRadius(stallW * 0.025f, stallW * 0.025f),
    )
    drawLine(
        PixelColors.WoodDark.copy(alpha = 0.7f),
        start = Offset(crateX, crateY + crateH / 2f),
        end = Offset(crateX + crateW, crateY + crateH / 2f),
        strokeWidth = stallW * 0.018f,
        cap = StrokeCap.Round,
    )
    val barrelW = stallW * 0.19f
    val barrelH = totalH * 0.24f
    val barrelX = left + stallW * 0.74f
    val barrelY = baseY - barrelH
    drawRoundRect(
        PixelColors.WoodMid,
        topLeft = Offset(barrelX, barrelY),
        size = Size(barrelW, barrelH),
        cornerRadius = CornerRadius(barrelW * 0.32f, barrelW * 0.32f),
    )
    listOf(0.28f, 0.68f).forEach { fy ->
        drawLine(
            PixelColors.WoodDark,
            start = Offset(barrelX - barrelW * 0.04f, barrelY + barrelH * fy),
            end = Offset(barrelX + barrelW * 1.04f, barrelY + barrelH * fy),
            strokeWidth = stallW * 0.02f,
            cap = StrokeCap.Round,
        )
    }

    // Toldo trapezoidal a dos tonos con borde festoneado (scallops), recortado por su silueta.
    val topLeftX = left + stallW * 0.04f
    val topRightX = left + stallW * 0.96f
    val bottomLeftX = left - stallW * 0.02f
    val bottomRightX = left + stallW * 1.02f
    val scallopCount = 6
    val scallopW = (bottomRightX - bottomLeftX) / scallopCount
    val scallopRise = totalH * 0.045f
    val awning = Path().apply {
        moveTo(topLeftX, awningTop)
        lineTo(topRightX, awningTop)
        lineTo(bottomRightX, awningBottom)
        for (i in 0 until scallopCount) {
            val x1 = bottomRightX - scallopW * (i + 1)
            val xMid = bottomRightX - scallopW * (i + 0.5f)
            cubicTo(xMid + scallopW * 0.22f, awningBottom - scallopRise, xMid - scallopW * 0.22f, awningBottom - scallopRise, x1, awningBottom)
        }
        close()
    }
    drawPath(awning, awningMain)
    clipPath(awning) {
        for (i in 0 until scallopCount) {
            if (i % 2 == 1) {
                val x = bottomLeftX + scallopW * i
                drawRect(
                    awningStripe,
                    topLeft = Offset(x, awningTop - totalH * 0.02f),
                    size = Size(scallopW, totalH * 0.32f),
                )
            }
        }
    }
}

/** Guirnalda de banderines triangulares colgando de una cuerda con comba entre dos puntos. */
private fun DrawScope.drawBunting(fromX: Float, toX: Float, topY: Float, sag: Float, flagH: Float) {
    val midX = (fromX + toX) / 2f
    val controlY = topY + sag * 2f
    val string = Path().apply {
        moveTo(fromX, topY)
        quadraticTo(midX, controlY, toX, topY)
    }
    drawPath(
        string,
        PixelColors.WoodDark.copy(alpha = 0.75f),
        style = Stroke(width = size.width * 0.006f, cap = StrokeCap.Round),
    )
    val colors = listOf(
        PixelColors.Roof, PixelColors.CoinGold, PixelColors.GrassDark, PixelColors.ShopPurpleTop,
    )
    val count = 7
    val flagHalfW = (toX - fromX) / (count * 2.4f)
    for (i in 0 until count) {
        val t = (i + 0.5f) / count
        val inv = 1f - t
        val x = inv * inv * fromX + 2f * inv * t * midX + t * t * toX
        val y = inv * inv * topY + 2f * inv * t * controlY + t * t * topY
        val flag = Path().apply {
            moveTo(x - flagHalfW, y)
            lineTo(x + flagHalfW, y)
            lineTo(x, y + flagH)
            close()
        }
        drawPath(flag, colors[i % colors.size])
    }
}

/** Callejón nocturno cerrado: cielo NightTop→NightLow a sangre, arco central, faroles y siluetas altas. */
private fun DrawScope.drawAlley() {
    val w = size.width
    val h = size.height

    // Cielo nocturno a pantalla completa, también en tema claro.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(PixelColors.NightTop, PixelColors.NightMid, PixelColors.NightLow),
            startY = 0f,
            endY = h,
        ),
        size = size,
    )
    drawSunOrMoon(dark = true)
    listOf(
        0.14f to 0.10f, 0.30f to 0.22f, 0.58f to 0.08f,
        0.42f to 0.32f, 0.08f to 0.30f, 0.66f to 0.36f,
    ).forEach { (fx, fy) ->
        drawCircle(PixelColors.Cloud.copy(alpha = 0.85f), radius = w * 0.007f, center = Offset(w * fx, h * fy))
    }
    drawSoftCloud(w * 0.18f, h * 0.34f, w * 0.020f, PixelColors.NightPurple.copy(alpha = 0.55f))

    // Suelo empedrado de la calle, en la franja baja.
    val ground = Path().apply {
        moveTo(0f, h * 0.86f)
        cubicTo(w * 0.35f, h * 0.83f, w * 0.65f, h * 0.83f, w, h * 0.86f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(ground, PixelColors.NightPurpleDark)

    // Arco central oscuro con su paso aún más oscuro, en segundo plano.
    drawPath(
        archPath(left = w * 0.29f, right = w * 0.71f, top = h * 0.30f, bottom = h * 0.90f),
        PixelColors.NightPurple,
    )
    drawPath(
        archPath(left = w * 0.39f, right = w * 0.61f, top = h * 0.44f, bottom = h * 0.90f),
        PixelColors.BgDark,
    )

    // Siluetas laterales más altas que las casitas de la plaza, a sangre.
    drawAlleyBuilding(left = -w * 0.02f, buildingW = w * 0.34f, top = h * 0.28f, bottom = h * 0.92f)
    drawAlleyBuilding(left = w * 0.68f, buildingW = w * 0.34f, top = h * 0.22f, bottom = h * 0.92f)

    // Faroles a ambos lados del arco, con halo cálido en primer plano.
    drawLantern(x = w * 0.24f, headY = h * 0.58f, baseY = h * 0.94f)
    drawLantern(x = w * 0.76f, headY = h * 0.58f, baseY = h * 0.94f)
}

/** Silueta de edificio del callejón con tejado y ventanas encendidas. */
private fun DrawScope.drawAlleyBuilding(left: Float, buildingW: Float, top: Float, bottom: Float) {
    val wallH = bottom - top
    drawRoundRect(
        PixelColors.NightPurpleDark,
        topLeft = Offset(left, top + wallH * 0.16f),
        size = Size(buildingW, wallH * 0.84f),
        cornerRadius = CornerRadius(buildingW * 0.05f, buildingW * 0.05f),
    )
    val roof = Path().apply {
        moveTo(left - buildingW * 0.03f, top + wallH * 0.20f)
        lineTo(left + buildingW * 0.50f, top)
        lineTo(left + buildingW * 1.03f, top + wallH * 0.20f)
        lineTo(left + buildingW * 1.03f, top + wallH * 0.26f)
        lineTo(left - buildingW * 0.03f, top + wallH * 0.26f)
        close()
    }
    drawPath(roof, PixelColors.NightPurple)
    // Ventanas encendidas en dos columnas; una apagada para no repetir patrón.
    val winW = buildingW * 0.16f
    val winH = wallH * 0.09f
    val lit = listOf(0.14f to 0.38f, 0.62f to 0.38f, 0.14f to 0.58f, 0.62f to 0.78f)
    lit.forEach { (fx, fy) ->
        drawRoundRect(
            PixelColors.Window,
            topLeft = Offset(left + buildingW * fx, top + wallH * fy),
            size = Size(winW, winH),
            cornerRadius = CornerRadius(winW * 0.25f, winW * 0.25f),
        )
    }
    drawRoundRect(
        PixelColors.NightPurple.copy(alpha = 0.8f),
        topLeft = Offset(left + buildingW * 0.62f, top + wallH * 0.58f),
        size = Size(winW, winH),
        cornerRadius = CornerRadius(winW * 0.25f, winW * 0.25f),
    )
    // Puerta oscura a ras de calle.
    drawRoundRect(
        PixelColors.BgDark,
        topLeft = Offset(left + buildingW * 0.40f, bottom - wallH * 0.20f),
        size = Size(buildingW * 0.20f, wallH * 0.20f),
        cornerRadius = CornerRadius(buildingW * 0.08f, buildingW * 0.08f),
    )
}

/** Camino con arco de medio punto: verticales y cúpula Bézier simétrica. */
private fun archPath(left: Float, right: Float, top: Float, bottom: Float): Path {
    val springY = top + (bottom - top) * 0.38f
    val shoulderY = top + (bottom - top) * 0.08f
    return Path().apply {
        moveTo(left, bottom)
        lineTo(left, springY)
        cubicTo(left, shoulderY, right, shoulderY, right, springY)
        lineTo(right, bottom)
        close()
    }
}

/** Farol del callejón: poste, halo cálido (SunLight) y luz (Window). */
private fun DrawScope.drawLantern(x: Float, headY: Float, baseY: Float) {
    val w = size.width
    val lampW = w * 0.055f
    val lampH = w * 0.075f
    drawCircle(PixelColors.SunLight.copy(alpha = 0.18f), radius = w * 0.085f, center = Offset(x, headY + lampH / 2f))
    drawCircle(PixelColors.SunLight.copy(alpha = 0.30f), radius = w * 0.055f, center = Offset(x, headY + lampH / 2f))
    drawLine(
        PixelColors.WoodDark,
        start = Offset(x, headY + lampH),
        end = Offset(x, baseY),
        strokeWidth = w * 0.012f,
        cap = StrokeCap.Round,
    )
    // Capucha del farol y caja de luz con marco cruzado.
    val cap = Path().apply {
        moveTo(x - lampW * 0.85f, headY)
        lineTo(x, headY - lampH * 0.55f)
        lineTo(x + lampW * 0.85f, headY)
        close()
    }
    drawPath(cap, PixelColors.RoofDark)
    drawRoundRect(
        PixelColors.Window,
        topLeft = Offset(x - lampW / 2f, headY),
        size = Size(lampW, lampH),
        cornerRadius = CornerRadius(lampW * 0.22f, lampW * 0.22f),
    )
    drawLine(
        PixelColors.WoodDark.copy(alpha = 0.8f),
        start = Offset(x, headY),
        end = Offset(x, headY + lampH),
        strokeWidth = w * 0.007f,
        cap = StrokeCap.Round,
    )
}

/**
 * Taller simplificado para Configuración: muro de madera degradado, estantería
 * y mesa esquemáticas en tonos apagados y una lámpara colgante. Sin detalle
 * fino: va pensado para quedar bajo el velo fuerte de la pantalla.
 */
private fun DrawScope.drawWorkshop(darkTheme: Boolean) {
    val w = size.width
    val h = size.height

    val wallColors = if (darkTheme) {
        listOf(PixelColors.WoodDark, PixelColors.SoilDark, PixelColors.BgDark)
    } else {
        listOf(PixelColors.WoodPale, PixelColors.WoodLight, PixelColors.WoodMid)
    }
    drawRect(
        brush = Brush.verticalGradient(colors = wallColors, startY = 0f, endY = h),
        size = size,
    )

    // Tablones verticales del muro (líneas tenues, sin detalle fino).
    val plankColor = PixelColors.WoodDark.copy(alpha = if (darkTheme) 0.45f else 0.28f)
    var plankX = w * 0.12f
    while (plankX < w) {
        drawLine(
            plankColor,
            start = Offset(plankX, 0f),
            end = Offset(plankX, h * 0.72f),
            strokeWidth = w * 0.006f,
            cap = StrokeCap.Round,
        )
        plankX += w * 0.12f
    }

    // Lámpara colgante cálida en la parte alta.
    val lampX = w * 0.50f
    drawLine(
        PixelColors.WoodDark,
        start = Offset(lampX, 0f),
        end = Offset(lampX, h * 0.16f),
        strokeWidth = w * 0.010f,
        cap = StrokeCap.Round,
    )
    val shade = Path().apply {
        moveTo(lampX - w * 0.09f, h * 0.23f)
        lineTo(lampX - w * 0.03f, h * 0.16f)
        lineTo(lampX + w * 0.03f, h * 0.16f)
        lineTo(lampX + w * 0.09f, h * 0.23f)
        close()
    }
    drawPath(shade, PixelColors.RoofDark.copy(alpha = 0.9f))
    drawCircle(PixelColors.SunLight.copy(alpha = 0.55f), radius = w * 0.028f, center = Offset(lampX, h * 0.245f))

    // Estantería grande a la izquierda: marco, tres baldas y bultos esquemáticos.
    val shelfLeft = w * 0.07f
    val shelfRight = w * 0.56f
    val shelfTop = h * 0.30f
    val shelfBottom = h * 0.66f
    drawRoundRect(
        PixelColors.WoodDark.copy(alpha = 0.85f),
        topLeft = Offset(shelfLeft, shelfTop),
        size = Size(shelfRight - shelfLeft, shelfBottom - shelfTop),
        cornerRadius = CornerRadius(w * 0.015f, w * 0.015f),
    )
    val shelfInner = PixelColors.WoodPale.copy(alpha = if (darkTheme) 0.16f else 0.35f)
    val shelfW = shelfRight - shelfLeft
    val shelfH = shelfBottom - shelfTop
    drawRoundRect(
        shelfInner,
        topLeft = Offset(shelfLeft + shelfW * 0.05f, shelfTop + shelfH * 0.05f),
        size = Size(shelfW * 0.90f, shelfH * 0.90f),
        cornerRadius = CornerRadius(w * 0.012f, w * 0.012f),
    )
    val mutedBoxColors = listOf(
        PixelColors.RoofDark, PixelColors.GrassDark, PixelColors.Soil, PixelColors.WoodMid,
    )
    val shelfRows = listOf(0.30f, 0.60f, 0.90f)
    shelfRows.forEachIndexed { row, fy ->
        val boardY = shelfTop + shelfH * fy
        drawRect(
            PixelColors.WoodDark.copy(alpha = 0.9f),
            topLeft = Offset(shelfLeft + shelfW * 0.04f, boardY),
            size = Size(shelfW * 0.92f, shelfH * 0.045f),
        )
        // Bultos sentados sobre cada balda (el primero va sobre la balda superior).
        val boxBaseY = boardY
        val boxColorsRow = listOf(mutedBoxColors[row % mutedBoxColors.size], mutedBoxColors[(row + 2) % mutedBoxColors.size])
        boxColorsRow.forEachIndexed { i, color ->
            val boxW = shelfW * (0.20f + (row + i) * 0.03f)
            val boxH = shelfH * (0.16f + (i % 2) * 0.04f)
            drawRoundRect(
                color.copy(alpha = 0.75f),
                topLeft = Offset(shelfLeft + shelfW * (0.12f + i * 0.38f), boxBaseY - boxH),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(w * 0.008f, w * 0.008f),
            )
        }
    }

    // Mesa de trabajo grande abajo a la derecha, con una caja encima.
    val tableLeft = w * 0.38f
    val tableRight = w * 0.95f
    val tableTopY = h * 0.74f
    val tableW = tableRight - tableLeft
    drawRoundRect(
        PixelColors.WoodDark.copy(alpha = 0.9f),
        topLeft = Offset(tableLeft, tableTopY),
        size = Size(tableW, h * 0.045f),
        cornerRadius = CornerRadius(w * 0.012f, w * 0.012f),
    )
    listOf(tableLeft + tableW * 0.08f, tableRight - tableW * 0.14f).forEach { legX ->
        drawRect(
            PixelColors.WoodDark.copy(alpha = 0.85f),
            topLeft = Offset(legX, tableTopY + h * 0.045f),
            size = Size(tableW * 0.06f, h * 0.20f),
        )
    }
    drawRoundRect(
        PixelColors.WoodLight.copy(alpha = 0.8f),
        topLeft = Offset(tableLeft + tableW * 0.55f, tableTopY - h * 0.09f),
        size = Size(tableW * 0.28f, h * 0.09f),
        cornerRadius = CornerRadius(w * 0.010f, w * 0.010f),
    )
    // Suelo de taller en la base.
    drawRect(
        PixelColors.SoilDark.copy(alpha = if (darkTheme) 0.85f else 0.55f),
        topLeft = Offset(0f, h * 0.93f),
        size = Size(w, h * 0.07f),
    )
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
