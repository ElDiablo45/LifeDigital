package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.dblife.app.ui.theme.PixelColors

/**
 * Tendero vectorial suave (sin rejilla pixel). Versión oscura para el
 * Mercado negro (capucha morada y parche en un ojo); versión diurna con
 * sombrero de paja para el Mercado. Cabeza circular, pelo/capucha con paths,
 * torso redondeado, brazos con manos y botas.
 */
@Composable
fun PixelShopkeeper(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val tunic = if (dark) Color(0xFF54387E) else PixelColors.ShirtTeal
    val apron = if (dark) PixelColors.NightPurpleDark else PixelColors.GreenDark
    val pants = if (dark) Color(0xFF2A2140) else PixelColors.PantsBrown
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        fun cx(f: Float) = w * f
        fun cy(f: Float) = h * f

        // Sombra suave bajo los pies.
        drawOval(
            Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(cx(0.24f), cy(0.93f)),
            size = Size(w * 0.52f, h * 0.045f),
        )
        // Piernas y botas.
        listOf(0.38f, 0.56f).forEach { x ->
            drawRoundRect(
                pants,
                topLeft = Offset(cx(x), cy(0.76f)),
                size = Size(w * 0.13f, h * 0.17f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f, w * 0.05f),
            )
            drawOval(
                PixelColors.BootsDark,
                topLeft = Offset(cx(x - 0.03f), cy(0.905f)),
                size = Size(w * 0.19f, h * 0.05f),
            )
        }
        // Brazos (líneas gruesas redondeadas) y manos.
        listOf(0.26f to 0.66f, 0.74f to 0.66f).forEach { (sx, hx) ->
            drawLine(
                color = tunic,
                start = Offset(cx(sx), cy(0.54f)),
                end = Offset(cx(hx), cy(0.68f)),
                strokeWidth = w * 0.11f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
            drawCircle(PixelColors.Skin, radius = w * 0.055f, center = Offset(cx(hx), cy(0.695f)))
        }
        // Torso redondeado con delantal.
        drawRoundRect(
            tunic,
            topLeft = Offset(cx(0.27f), cy(0.47f)),
            size = Size(w * 0.46f, h * 0.33f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.16f, w * 0.16f),
        )
        val apronPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx(0.38f), cy(0.55f))
            lineTo(cx(0.62f), cy(0.55f))
            lineTo(cx(0.66f), cy(0.79f))
            cubicTo(cx(0.58f), cy(0.815f), cx(0.42f), cy(0.815f), cx(0.34f), cy(0.79f))
            close()
        }
        drawPath(apronPath, apron)
        // Cuello.
        drawRoundRect(
            PixelColors.SkinDark,
            topLeft = Offset(cx(0.44f), cy(0.43f)),
            size = Size(w * 0.12f, h * 0.06f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f, w * 0.04f),
        )
        // Orejas y cabeza circular.
        drawCircle(PixelColors.Skin, radius = w * 0.045f, center = Offset(cx(0.315f), cy(0.30f)))
        drawCircle(PixelColors.Skin, radius = w * 0.045f, center = Offset(cx(0.685f), cy(0.30f)))
        if (dark) {
            // Capucha morada: círculo grande tras la cara y punta caída.
            drawCircle(PixelColors.NightPurple, radius = w * 0.255f, center = Offset(cx(0.50f), cy(0.285f)))
            val tip = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx(0.50f), cy(0.045f))
                cubicTo(cx(0.66f), cy(0.10f), cx(0.72f), cy(0.20f), cx(0.70f), cy(0.28f))
                cubicTo(cx(0.58f), cy(0.20f), cx(0.52f), cy(0.14f), cx(0.50f), cy(0.045f))
                close()
            }
            drawPath(tip, PixelColors.NightPurple)
            drawCircle(PixelColors.CoinGold, radius = w * 0.035f, center = Offset(cx(0.705f), cy(0.27f)))
        }
        drawCircle(PixelColors.Skin, radius = w * 0.205f, center = Offset(cx(0.50f), cy(0.305f)))
        if (!dark) {
            // Pelo castaño bajo el sombrero: dos mechones laterales.
            drawOval(
                PixelColors.HairBrown,
                topLeft = Offset(cx(0.315f), cy(0.17f)),
                size = Size(w * 0.13f, h * 0.13f),
            )
            drawOval(
                PixelColors.HairBrown,
                topLeft = Offset(cx(0.555f), cy(0.17f)),
                size = Size(w * 0.13f, h * 0.13f),
            )
        }
        // Mejillas sonrosadas.
        drawCircle(Color(0xFFF27EA9).copy(alpha = 0.45f), radius = w * 0.045f, center = Offset(cx(0.39f), cy(0.345f)))
        drawCircle(Color(0xFFF27EA9).copy(alpha = 0.45f), radius = w * 0.045f, center = Offset(cx(0.61f), cy(0.345f)))
        // Ojos, sonrisa y nariz mínima.
        drawCircle(PixelColors.Ink, radius = w * 0.022f, center = Offset(cx(0.43f), cy(0.30f)))
        if (dark) {
            // Parche en el ojo derecho con su correa.
            drawLine(
                color = PixelColors.Ink,
                start = Offset(cx(0.36f), cy(0.20f)),
                end = Offset(cx(0.64f), cy(0.34f)),
                strokeWidth = w * 0.025f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
            drawCircle(PixelColors.Ink, radius = w * 0.052f, center = Offset(cx(0.575f), cy(0.30f)))
            drawCircle(Color.White.copy(alpha = 0.35f), radius = w * 0.016f, center = Offset(cx(0.558f), cy(0.285f)))
        } else {
            drawCircle(PixelColors.Ink, radius = w * 0.022f, center = Offset(cx(0.57f), cy(0.30f)))
        }
        drawArc(
            color = PixelColors.Ink,
            startAngle = 25f, sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(cx(0.42f), cy(0.325f)),
            size = Size(w * 0.16f, h * 0.07f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = w * 0.025f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            ),
        )
        drawLine(
            color = PixelColors.SkinDark,
            start = Offset(cx(0.50f), cy(0.315f)),
            end = Offset(cx(0.485f), cy(0.345f)),
            strokeWidth = w * 0.02f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        if (!dark) {
            // Sombrero de paja: cúpula con banda y ala elíptica ancha.
            val dome = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx(0.36f), cy(0.185f))
                cubicTo(cx(0.37f), cy(0.07f), cx(0.44f), cy(0.035f), cx(0.50f), cy(0.035f))
                cubicTo(cx(0.56f), cy(0.035f), cx(0.63f), cy(0.07f), cx(0.64f), cy(0.185f))
                close()
            }
            drawPath(dome, Color(0xFFFFD76A))
            drawOval(
                Color(0xFFFFD76A),
                topLeft = Offset(cx(0.17f), cy(0.155f)),
                size = Size(w * 0.66f, h * 0.075f),
            )
            drawRoundRect(
                PixelColors.Roof,
                topLeft = Offset(cx(0.355f), cy(0.145f)),
                size = Size(w * 0.29f, h * 0.035f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.015f, w * 0.015f),
            )
        }
    }
}
