package com.dblife.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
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
 * Kit visual del rediseño oscuro/claro (Task 2): componentes y tokens de
 * lectura para que ninguna pantalla invente su estilo. Todo el color sale
 * de `MaterialTheme.colorScheme` (tema dual de `PixelTheme`) o de
 * `PixelColors`; cero hex en las pantallas.
 *
 * - Botón primario violeta: `primary` sólido (el degradado a `secondary`
 *   bajaría el contraste del texto blanco en oscuro: #A78BFA no llega a
 *   4.5:1), texto `onPrimary`, radio 16 dp, altura 48 dp, ripple de Material
 *   y escala de presión 0.97 con `graphicsLayer` (no desplaza el layout).
 * - Botón de acción verde: en oscuro relleno #57D977 (`GreenActionDark`)
 *   con texto #06130B; en claro `GreenLight` con blanco.
 * - Botón dorado: acento de recompensa/equipamiento, texto tinta sólido en
 *   ambos temas (sobre el dorado, el texto claro no llegaría a 4.5:1).
 * - Botón tonal: superficie por tema con borde `outline`.
 * - Deshabilitado real en los cuatro: `enabled=false` de Material (semántica
 *   `disabled`, sin acción) con contenedor/texto deshabilitados del esquema.
 * - Tarjetas: fondo `card` por tema, borde 1 dp `outline`, radio 20 dp y
 *   sombra solo en claro (en oscuro manda el borde).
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

/** Fondo de tarjeta por tema: CardDark en oscuro, blanco en claro. */
@Composable
fun pixelCardColor(): Color =
    if (isSystemInDarkTheme()) PixelColors.CardDark else PixelColors.CardWhite

/** Fondo elevado por tema (diálogos, avisos): CardDarkElevated / blanco. */
@Composable
fun pixelCardElevatedColor(): Color =
    if (isSystemInDarkTheme()) PixelColors.CardDarkElevated else PixelColors.CardWhite

/** Borde fino de tarjeta por tema (≥3:1 verificado en ThemeContrastTest). */
@Composable
fun pixelBorderColor(): Color = MaterialTheme.colorScheme.outline

/** Borde de tarjeta del kit: 1 dp con el token `outline` del tema. */
@Composable
fun pixelSubtleBorder(): BorderStroke = BorderStroke(1.dp, pixelBorderColor())

/** Sombra de tarjeta: suave solo en claro; en oscuro, elevación por tono. */
@Composable
fun pixelCardElevation(): Dp = if (isSystemInDarkTheme()) 0.dp else 2.dp

/** Texto principal por tema. */
@Composable
fun pixelPrimaryText(): Color = MaterialTheme.colorScheme.onSurface

/** Texto secundario por tema (≥4.5:1 sobre tarjeta en ambos temas). */
@Composable
fun pixelSecondaryText(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** Texto de acento (títulos de sección): secondary en oscuro, primary en claro. */
@Composable
fun pixelAccentText(): Color =
    if (isSystemInDarkTheme()) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }

/** Color primario (marca) del tema en curso. */
@Composable
fun pixelPrimaryColor(): Color = MaterialTheme.colorScheme.primary

/** Color de error del tema en curso (errores, castigos, «con fallos»). */
@Composable
fun pixelErrorText(): Color = MaterialTheme.colorScheme.error

/** Texto sobre el color de error del tema en curso. */
@Composable
fun pixelOnErrorColor(): Color = MaterialTheme.colorScheme.onError

/** Relleno del botón verde de acción según tema. */
@Composable
fun pixelGreenActionColor(): Color =
    if (isSystemInDarkTheme()) PixelColors.GreenActionDark else PixelColors.GreenLight

/** Texto sobre el verde de acción según tema (oscuro sobre #57D977). */
@Composable
fun pixelOnGreenActionColor(): Color =
    if (isSystemInDarkTheme()) PixelColors.GreenActionDarkText else PixelColors.CardWhite

/** Verde como texto sobre tarjeta/fondo según tema. */
@Composable
fun pixelGreenText(): Color =
    if (isSystemInDarkTheme()) PixelColors.GreenActionDark else PixelColors.GreenLight

/** Dorado como texto sobre tarjeta/fondo según tema. */
@Composable
fun pixelGoldText(): Color =
    if (isSystemInDarkTheme()) PixelColors.ShopGold else PixelColors.GoldTextLight

/** Contenedor deshabilitado del esquema (chips y campos inactivos). */
@Composable
fun pixelDisabledContainer(): Color =
    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

/**
 * Cristal «Aldea viva» (Task 2): superficie del tema con alpha sobre la
 * escena (`GlassDark` 0.92 en oscuro / `GlassLight` 0.94 en claro). El texto
 * que va encima es siempre `onSurface` (ThemeContrastTest verifica ≥4.5:1
 * del cristal compuesto sobre el color de escena más desfavorable).
 */
@Composable
fun pixelGlassColor(): Color =
    if (isSystemInDarkTheme()) PixelColors.GlassDark else PixelColors.GlassLight

/**
 * Fondo elevado semitransparente para las píldoras del HUD sobre la escena:
 * oscuro en ambos temas (la escena es cielo, de día o de noche) con el texto
 * crema siempre legible; el borde fino es el token `outline` de cada tema.
 */
@Composable
fun pixelHudColor(): Color =
    if (isSystemInDarkTheme()) {
        PixelColors.CardDarkElevated.copy(alpha = 0.9f)
    } else {
        PixelColors.ShopPurpleDark.copy(alpha = 0.82f)
    }

private enum class PixelButtonKind { PRIMARY, ACTION, GOLD, TONAL }

/** Botón principal violeta del kit (radio 16 dp, altura 48 dp, presión 0.97). */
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

/** Botón verde de acción del kit (+1, Completar, Comprar). */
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

/** Botón dorado del kit (recompensas, equipar, anular con escudo). */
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
 * Botón de cristal del kit (Task 4 de Aldea viva): contenedor
 * [pixelGlassColor] con borde fino `outline` y texto `onSurface`, para
 * flotar sobre la escena o sobre el borde de la lámina de Inicio. Misma
 * presión 0.97, radio 16 dp y altura 48 dp que el resto; el relleno
 * horizontal es menor (6 dp) porque comparte fila a tercios con etiquetas
 * largas («Configuración», «Estadísticas»).
 */
@Composable
fun PixelGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxLines: Int = 1,
    fontSize: TextUnit = 15.sp,
) {
    val scheme = MaterialTheme.colorScheme
    PixelKitButtonImpl(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = pixelGlassColor(),
        contentColor = scheme.onSurface,
        border = pixelSubtleBorder(),
        maxLines = maxLines,
        fontSize = fontSize,
        disabledContainerColor = scheme.onSurface.copy(alpha = 0.12f),
        disabledContentColor = scheme.onSurface.copy(alpha = 0.38f),
        contentHorizontalPadding = 6.dp,
    )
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
        disabledContainerColor = scheme.onSurface.copy(alpha = 0.12f),
        disabledContentColor = scheme.onSurface.copy(alpha = 0.38f),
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
        PixelButtonKind.ACTION -> pixelGreenActionColor()
        PixelButtonKind.GOLD -> PixelColors.GoldAction
        PixelButtonKind.TONAL -> pixelSurfaceVariantColor()
    }
    val contentColor = when (kind) {
        PixelButtonKind.PRIMARY -> scheme.onPrimary
        PixelButtonKind.ACTION -> pixelOnGreenActionColor()
        PixelButtonKind.GOLD -> PixelColors.Ink
        PixelButtonKind.TONAL -> scheme.onSurface
    }
    PixelKitButtonImpl(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        border = if (kind == PixelButtonKind.TONAL) pixelSubtleBorder() else null,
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
            .height(PixelSpacing.ButtonHeight)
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
