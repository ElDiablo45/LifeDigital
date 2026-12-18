package com.dblife.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
 * Moneda Lucide (`circle-dollar-sign`) para el saldo: línea fina en el tinte
 * elegido (blanco del tema por defecto, o `PriceGold` en destacados).
 */
@Composable
fun PixelHudCoinIcon(
    modifier: Modifier = Modifier,
    tint: Color = pixelPrimaryText(),
) {
    Icon(
        painter = painterResource(R.drawable.ic_lucide_circle_dollar_sign),
        contentDescription = null,
        tint = tint,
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
 * número de días con dígitos tabulares y, si aplica el bonus, «+X%» en azul
 * de acento. La fila lleva la semántica completa ([streakFullText]).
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
            tint = if (streakDays > 0) PixelColors.PriceGold else PixelColors.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = streakDays.toString(),
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = pixelPrimaryText(),
            style = TextStyle(fontFeatureSettings = "tnum"),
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
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Barra de progreso fina profesional: pista del token `SurfaceHighlight` y
 * relleno sólido (azul de acento en curso, verde `Success` al completar),
 * extremos redondos y brillo sutil superior. El relleno anima solo el valor
 * (tween 350 ms); con el movimiento reducido apagado salta directo.
 */
@Composable
fun PixelProgressBar(
    currentQty: Int,
    targetQty: Int,
    completed: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    fillColorOverride: Color? = null,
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
    val trackColor = PixelColors.SurfaceHighlight
    val fillColor = fillColorOverride ?: if (completed) PixelColors.Success else PixelColors.Accent
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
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
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                ),
                topLeft = Offset(0f, 0f),
                size = Size(fillW, size.height * 0.55f),
                cornerRadius = corner,
            )
        }
    }
}

/**
 * Banner de estado o error limpio con icono semántico, superficie suave y
 * botón de cierre opcional (48 dp) para evitar mensajes pegados sin salida.
 */
@Composable
fun PixelBannerSurface(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    val bgColor = if (isError) PixelColors.DangerSoft else PixelColors.SuccessSoft
    val borderColor = if (isError) {
        PixelColors.Danger.copy(alpha = 0.55f)
    } else {
        PixelColors.Success.copy(alpha = 0.55f)
    }
    val textColor = if (isError) PixelColors.Danger else PixelColors.Success
    val iconRes = if (isError) R.drawable.ic_lucide_x else R.drawable.ic_lucide_check
    Surface(
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(
                start = 12.dp,
                end = if (onDismiss != null) 4.dp else 12.dp,
                top = 10.dp,
                bottom = 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(textColor.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = text,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                modifier = Modifier.weight(1f),
            )
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lucide_x),
                        contentDescription = "Cerrar aviso",
                        tint = textColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
