package com.dblife.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing

/**
 * Kit visual profesional (tema único oscuro): componentes y tokens de
 * lectura para que ninguna pantalla invente su estilo. Todo el color sale
 * de `MaterialTheme.colorScheme` (esquema único de `PixelTheme`) o de
 * `PixelColors`; cero hex en las pantallas.
 *
 * - Botón primario azul: `primary` (#2563EB) sólido con texto `onPrimary`,
 *   radio 16 dp, altura 48 dp, ripple de Material y escala de presión 0.97
 *   con `graphicsLayer` (no desplaza el layout).
 * - Botón de acción: el mismo azul de acento (Comprar/Completar/Equipar).
 * - Botón dorado y botón tonal: neutros (`surfaceElevated` con borde fino
 *   `outline` y texto primario) para acciones secundarias.
 * - Deshabilitado real en los cuatro: `enabled=false` de Material (semántica
 *   `disabled`, sin acción) con contenedor/texto deshabilitados del esquema.
 * - Tarjetas: fondo `surface`, borde 1 dp `outline`, radio 16 dp, sin sombra
 *   (en el tema oscuro manda el borde fino).
 */

/** Fondo de pantalla del tema en curso. */
@Composable
fun pixelScreenColor(): Color = MaterialTheme.colorScheme.background

/** Superficie base (barra inferior, tiras) del tema en curso. */
@Composable
fun pixelSurfaceColor(): Color = MaterialTheme.colorScheme.surface

/** Variante de superficie (losetas de icono, pistas suaves) por tema. */
@Composable
fun pixelSurfaceVariantColor(): Color = MaterialTheme.colorScheme.surfaceVariant

/** Fondo de panel/tarjeta del tema único (`surface`, #141416). */
@Composable
fun pixelCardColor(): Color = MaterialTheme.colorScheme.surface

/** Fondo elevado (diálogos, avisos, losetas): `surfaceElevated` (#1B1B1E). */
@Composable
fun pixelCardElevatedColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

/** Borde fino de panel del mockup aprobado (1 dp, token `outline`). */
@Composable
fun pixelBorderColor(): Color = MaterialTheme.colorScheme.outline

/** Borde de tarjeta del kit: 1 dp con el token `outline` del tema. */
@Composable
fun pixelSubtleBorder(): BorderStroke = BorderStroke(1.dp, pixelBorderColor())

/** Sin sombra de tarjeta en el tema oscuro profesional: manda el borde. */
@Composable
fun pixelCardElevation(): Dp = 0.dp

/** Texto principal del tema. */
@Composable
fun pixelPrimaryText(): Color = MaterialTheme.colorScheme.onSurface

/** Texto secundario del tema (≥4.5:1 sobre tarjeta, ThemeContrastTest). */
@Composable
fun pixelSecondaryText(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** Texto de acento (títulos de sección, indicadores): `#60A5FA`. */
@Composable
fun pixelAccentText(): Color = MaterialTheme.colorScheme.secondary

/** Color primario (marca) del tema en curso. */
@Composable
fun pixelPrimaryColor(): Color = MaterialTheme.colorScheme.primary

/** Color de error del tema en curso (errores, castigos, «con fallos»). */
@Composable
fun pixelErrorText(): Color = MaterialTheme.colorScheme.error

/** Texto sobre el color de error del tema en curso. */
@Composable
fun pixelOnErrorColor(): Color = MaterialTheme.colorScheme.onError

/** Relleno del botón de acción principal: azul de acento (#2563EB). */
@Composable
fun pixelActionColor(): Color = MaterialTheme.colorScheme.primary

/** Texto sobre el azul de acción (blanco sobre `primary`). */
@Composable
fun pixelOnActionColor(): Color = MaterialTheme.colorScheme.onPrimary

/** Verde semántico como texto/borde (completadas, «Nuevo», info). */
@Composable
fun pixelGreenText(): Color = PixelColors.Success

/** Amarillo de precio con moneda en tienda (`PriceGold`, solo precios). */
@Composable
fun pixelGoldText(): Color = PixelColors.PriceGold

/** Contenedor deshabilitado del esquema (chips y campos inactivos). */
@Composable
fun pixelDisabledContainer(): Color =
    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

private enum class PixelButtonKind { PRIMARY, ACTION, GOLD, TONAL }

/** Botón principal azul del kit (radio 16 dp, altura 48 dp, presión 0.97). */
@Composable
fun PixelPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxLines: Int = 1,
    fontSize: TextUnit = 15.sp,
) {
    PixelKitButton(PixelButtonKind.PRIMARY, text, onClick, modifier, enabled, maxLines, fontSize)
}

/** Botón azul de acción del kit (+1, Completar, Comprar). */
@Composable
fun PixelActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxLines: Int = 1,
    fontSize: TextUnit = 15.sp,
) {
    PixelKitButton(PixelButtonKind.ACTION, text, onClick, modifier, enabled, maxLines, fontSize)
}

/** Botón neutro elevado del kit (acciones secundarias: anular con escudo, equipar en listas). */
@Composable
fun PixelGoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxLines: Int = 1,
    fontSize: TextUnit = 15.sp,
) {
    PixelKitButton(PixelButtonKind.GOLD, text, onClick, modifier, enabled, maxLines, fontSize)
}

/** Botón tonal del kit (acciones secundarias: volver, actualizar, +1). */
@Composable
fun PixelTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxLines: Int = 1,
    fontSize: TextUnit = 15.sp,
) {
    PixelKitButton(PixelButtonKind.TONAL, text, onClick, modifier, enabled, maxLines, fontSize)
}

/**
 * Botón del kit con colores explícitos (puente para envoltorios previos como
 * `ConfigActionButton`, que reciben el contenedor ya decidido por el llamante
 * con tokens del tema). Misma presión 0.97, radio y altura que el resto.
 */
@Composable
fun PixelColoredButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color,
    contentColor: Color,
    maxLines: Int = 1,
    fontSize: TextUnit = 15.sp,
    // El llamante puede fijar los tintes deshabilitados si su superficie
    // lo requiere; por defecto mandan los del esquema.
    disabledContainerColor: Color? = null,
    disabledContentColor: Color? = null,
) {
    val scheme = MaterialTheme.colorScheme
    PixelKitButtonImpl(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        border = null,
        maxLines = maxLines,
        fontSize = fontSize,
        disabledContainerColor = disabledContainerColor
            ?: scheme.onSurface.copy(alpha = 0.12f),
        disabledContentColor = disabledContentColor
            ?: scheme.onSurface.copy(alpha = 0.38f),
    )
}

@Composable
private fun PixelKitButton(
    kind: PixelButtonKind,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    maxLines: Int,
    fontSize: TextUnit,
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor = when (kind) {
        PixelButtonKind.PRIMARY -> scheme.primary
        PixelButtonKind.ACTION -> scheme.primary
        PixelButtonKind.GOLD -> scheme.surfaceContainerHigh
        PixelButtonKind.TONAL -> scheme.surfaceContainerHigh
    }
    val contentColor = when (kind) {
        PixelButtonKind.PRIMARY -> scheme.onPrimary
        PixelButtonKind.ACTION -> scheme.onPrimary
        PixelButtonKind.GOLD -> scheme.onSurface
        PixelButtonKind.TONAL -> scheme.onSurface
    }
    PixelKitButtonImpl(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        border = if (kind == PixelButtonKind.PRIMARY || kind == PixelButtonKind.ACTION) null else pixelSubtleBorder(),
        maxLines = maxLines,
        fontSize = fontSize,
        disabledContainerColor = scheme.onSurface.copy(alpha = 0.12f),
        disabledContentColor = scheme.onSurface.copy(alpha = 0.38f),
    )
}

@Composable
private fun PixelKitButtonImpl(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke?,
    maxLines: Int,
    fontSize: TextUnit,
    disabledContainerColor: Color,
    disabledContentColor: Color,
    contentHorizontalPadding: Dp = 12.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val breathing = LocalPixelBreathing.current
    val targetScale = if (pressed && enabled) 0.97f else 1f
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (breathing) tween(durationMillis = 120) else snap(),
        label = "pixelButtonPress",
    )
    val scale = if (breathing) animatedScale else targetScale
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = border,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = disabledContainerColor,
            disabledContentColor = disabledContentColor,
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = contentHorizontalPadding, vertical = 8.dp),
        modifier = modifier
            .heightIn(min = PixelSpacing.ButtonHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            maxLines = maxLines,
            textAlign = TextAlign.Center,
        )
    }
}
