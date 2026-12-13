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
import androidx.compose.ui.graphics.Color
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

/**
 * Corazones Lucide: llenos con [R.drawable.ic_lucide_heart_filled] teñidos
 * del token `Danger`; los que faltan, con el contorno
 * [R.drawable.ic_lucide_heart] en `TextMuted` (se leen como corazón, nunca
 * un hueco). Decorativos junto a la píldora: la semántica «Vidas: X de 5»
 * vive en el contenedor de cada pantalla.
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
            Icon(
                painter = painterResource(
                    if (filled) R.drawable.ic_lucide_heart_filled else R.drawable.ic_lucide_heart,
                ),
                contentDescription = null,
                tint = if (filled) PixelColors.Danger else PixelColors.TextMuted,
                modifier = Modifier.size(heartSize),
            )
        }
    }
}

/**
 * Moneda Lucide (`circle-dollar-sign`) para el saldo: línea fina en blanco
 * del tema. Decorativa junto a la cifra: el sentido lo da el texto visible
 * y la semántica «Monedas: N» del contenedor.
 */
@Composable
fun PixelHudCoinIcon(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_lucide_circle_dollar_sign),
        contentDescription = null,
        tint = pixelPrimaryText(),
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
 * Segmento de racha del saldo: fuego Lucide (`flame`) en gris secundario +
 * número de días y, si aplica el bonus, «+X%» en azul de acento. La fila
 * lleva la semántica completa ([streakFullText]: «Racha: N días» + bonus);
 * los textos visibles van en una línea con elipsis para no empujar la fila
 * fuera de pantalla a 320 dp / fuente ×1.3.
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
            painter = painterResource(R.drawable.ic_lucide_flame),
            contentDescription = null,
            tint = PixelColors.TextSecondary,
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
                color = PixelColors.AccentText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Barra de progreso fina profesional: pista del token `outline` y relleno
 * sólido (azul de acento en curso, verde `Success` al completar), extremos
 * redondos. El relleno anima solo el valor (tween 350 ms, sin animar
 * medidas); con el movimiento reducido apagado se muestra el final.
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
    val trackColor = MaterialTheme.colorScheme.outline
    val fillColor = if (completed) PixelColors.Success else PixelColors.Accent
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp),
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, 0f),
            size = size,
            cornerRadius = corner,
        )
        if (fraction > 0f) {
            val fillW = (size.width * fraction).coerceAtLeast(size.height)
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(0f, 0f),
                size = Size(fillW, size.height),
                cornerRadius = corner,
            )
        }
    }
}
