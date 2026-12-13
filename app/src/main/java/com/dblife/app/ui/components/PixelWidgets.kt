package com.dblife.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.R
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.Levels
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelColors
import kotlin.math.roundToInt

/**
 * Corazones de librería (Material Symbol `favorite`, drawables locales):
 * llenos con [R.drawable.ic_heart_filled] teñidos del token `HeartRed`;
 * los que faltan, con [R.drawable.ic_heart_empty] (contorno FILL 0) teñidos
 * del token apagado por tema (`HeartEmpty` en oscuro, `HeartEmptyLight` en
 * claro —#D8C7C0 medía ~1.58:1 sobre el cristal claro; el tono claro mide
 * 3.19:1, ver ThemeContrastTest—; se leen como corazón, nunca un hueco).
 * Decorativos junto a la píldora: la semántica «Vidas: X de 5» vive en el
 * contenedor de cada pantalla, así que estos iconos no aportan descripción.
 */
@Composable
fun PixelHearts(
    modifier: Modifier = Modifier,
    lives: Int,
    maxLives: Int = GameConfig.maxLives,
    heartSize: androidx.compose.ui.unit.Dp = 22.dp,
) {
    val emptyTint = if (isSystemInDarkTheme()) {
        PixelColors.HeartEmpty
    } else {
        PixelColors.HeartEmptyLight
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(maxLives.coerceAtLeast(1)) { index ->
            val filled = index < lives
            Icon(
                painter = painterResource(
                    if (filled) R.drawable.ic_heart_filled else R.drawable.ic_heart_empty,
                ),
                contentDescription = null,
                tint = if (filled) PixelColors.HeartRed else emptyTint,
                modifier = Modifier.size(heartSize),
            )
        }
    }
}

/**
 * Moneda de librería para el HUD (Material Symbol `monetization_on` FILL 1,
 * [R.drawable.ic_coin]): dorado de texto del tema ([pixelGoldText], ≥4.5:1
 * sobre el cristal en ambos temas). Decorativa junto a la cifra: el sentido
 * lo da el texto visible y la semántica «Monedas: N» de la píldora.
 */
@Composable
fun PixelHudCoinIcon(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_coin),
        contentDescription = null,
        tint = pixelGoldText(),
        modifier = modifier,
    )
}

/** Texto completo de la racha tal y como se anunciaba en el antiguo chip. */
internal fun streakFullText(streakDays: Int): String {
    val base = if (streakDays == 1) "Racha: 1 día" else "Racha: $streakDays días"
    val bonus = Levels.streakBonusPercent(streakDays)
    return if (bonus > 0) "$base · +$bonus%" else base
}

/**
 * Segmento de racha del HUD: fuego de librería (Material Symbol
 * `local_fire_department` FILL 1, [R.drawable.ic_fire]) + número de días y,
 * si aplica el bonus, «+X%». La fila lleva la semántica completa
 * ([streakFullText]: «Racha: N días» + bonus) que antes vivía en el chip de
 * texto de la fila 2; los textos visibles van en una línea con elipsis para
 * no empujar la píldora fuera de pantalla a 320 dp / fuente ×1.3.
 */
@Composable
fun PixelStreakSegment(
    streakDays: Int,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
) {
    val bonus = Levels.streakBonusPercent(streakDays)
    Row(
        // clearAndSetSemantics: TalkBack lee solo el texto completo de la
        // racha, sin volver a leer el número suelto de los Text hijos.
        modifier = modifier.clearAndSetSemantics {
            contentDescription = streakFullText(streakDays)
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_fire),
            contentDescription = null,
            tint = pixelGoldText(),
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = streakDays.toString(),
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = pixelPrimaryText(),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (bonus > 0) {
            Text(
                text = "+$bonus%",
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = pixelGoldText(),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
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
