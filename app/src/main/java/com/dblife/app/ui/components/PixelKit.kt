package com.dblife.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.R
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

/** Superficie interactiva destacada (#222227). */
@Composable
fun pixelSurfaceHighlightColor(): Color = PixelColors.SurfaceHighlight

/** Fondo de loseta limpia de inventario (#101012). */
@Composable
fun pixelInventoryTileColor(): Color = PixelColors.InventoryTile

/** Fondos semánticos suaves del sistema oscuro premium. */
@Composable
fun pixelAccentSoftColor(): Color = PixelColors.AccentSoft

@Composable
fun pixelSuccessSoftColor(): Color = PixelColors.SuccessSoft

@Composable
fun pixelDangerSoftColor(): Color = PixelColors.DangerSoft

@Composable
fun pixelGoldSoftColor(): Color = PixelColors.GoldSoft

/** Borde fino de panel del mockup aprobado (1 dp, token `outline`). */
@Composable
fun pixelBorderColor(): Color = MaterialTheme.colorScheme.outline

/** Borde de mayor definición para controles secundarios e interactivos. */
@Composable
fun pixelBorderStrongColor(): Color = PixelColors.BorderStrong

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

/** Contenedor deshabilitado del esquema (chips y campos inactivos). */
@Composable
fun pixelDisabledContainer(): Color =
    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

private enum class PixelButtonKind { PRIMARY, ACTION, GOLD, TONAL, DANGER }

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
 * Botón destructivo semántico (rojo suave sobre `#261216` con borde fino de
 * peligro) para acciones irreversibles como «Borrar» o «Quitar imagen».
 */
@Composable
fun PixelDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxLines: Int = 1,
    fontSize: TextUnit = 15.sp,
) {
    PixelKitButton(PixelButtonKind.DANGER, text, onClick, modifier, enabled, maxLines, fontSize)
}

/**
 * Botón de navegación «Volver» sobrio y tonal con flecha izquierda Lucide,
 * evitando que el botón de retroceso compita visualmente con el CTA primario.
 * Mantiene el texto visible «Volver» y el mínimo táctil de 48 dp.
 */
@Composable
fun PixelGhostBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = "Volver",
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val breathing = LocalPixelBreathing.current
    val targetScale = if (pressed && enabled) 0.97f else 1f
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (breathing) tween(durationMillis = 120) else snap(),
        label = "pixelBackButtonPress",
    )
    val scale = if (breathing) animatedScale else targetScale
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pressed) {
        if (pressed && enabled && breathing) {
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        }
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PixelColors.BorderStrong),
        colors = ButtonDefaults.buttonColors(
            containerColor = PixelColors.SurfaceElevated,
            contentColor = PixelColors.TextPrimary,
            disabledContainerColor = pixelDisabledContainer(),
            disabledContentColor = PixelColors.TextSecondary,
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = modifier
            .heightIn(min = PixelSpacing.ButtonHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_lucide_arrow_left),
                contentDescription = null,
                tint = PixelColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/**
 * Panel obsidiana premium con superficie sutilmente iluminada en el borde
 * superior (destello especular de 1 dp al 5 % de blanco), radio constante y
 * borde fino. Mantiene 0 dp de sombra para preservar la nitidez OLED.
 */
@Composable
fun ObsidianCard(
    modifier: Modifier = Modifier,
    containerColor: Color = pixelCardColor(),
    borderColor: Color = pixelBorderColor(),
    cornerRadius: Dp = 18.dp,
    highlightColor: Color = Color.White.copy(alpha = 0.055f),
    contentPadding: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shape = shape,
        shadowElevation = 0.dp,
        modifier = modifier.drawWithContent {
            drawContent()
            val strokePx = 1.dp.toPx()
            val inset = cornerRadius.toPx().coerceAtMost(size.width * 0.25f)
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, highlightColor, Color.Transparent),
                    startX = inset,
                    endX = size.width - inset,
                ),
                start = Offset(inset, strokePx),
                end = Offset(size.width - inset, strokePx),
                strokeWidth = strokePx,
            )
        },
    ) {
        Column(
            modifier = if (contentPadding > 0.dp) Modifier.padding(contentPadding) else Modifier,
            content = content,
        )
    }
}

/**
 * Escenario con foco radial sutil y sombra de apoyo para el sprite del
 * personaje, evitando que flote en un vacío negro plano mientras respeta
 * su estaticidad e integridad visual.
 */
@Composable
fun HeroSpotlightStage(
    modifier: Modifier = Modifier,
    glowColor: Color = PixelColors.Accent,
    glowAlpha: Float = 0.14f,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.drawBehind {
            val center = Offset(size.width / 2f, size.height * 0.48f)
            val radius = maxOf(size.width, size.height) * 0.54f
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to glowColor.copy(alpha = glowAlpha),
                        0.52f to glowColor.copy(alpha = glowAlpha * 0.35f),
                        1f to Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                center = center,
                radius = radius,
            )
            val floorW = (size.height * 0.72f).coerceAtMost(size.width * 0.55f)
            val floorH = (size.height * 0.11f).coerceAtLeast(10.dp.toPx())
            drawOval(
                color = Color.Black.copy(alpha = 0.55f),
                topLeft = Offset((size.width - floorW) / 2f, size.height * 0.86f - floorH / 2f),
                size = Size(floorW, floorH),
            )
            drawRoundRect(
                color = glowColor.copy(alpha = glowAlpha * 0.45f),
                topLeft = Offset((size.width - floorW * 0.65f) / 2f, size.height * 0.88f),
                size = Size(floorW * 0.65f, 1.5.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            )
        },
        contentAlignment = Alignment.Center,
        content = content,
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
        PixelButtonKind.DANGER -> PixelColors.DangerSoft
    }
    val contentColor = when (kind) {
        PixelButtonKind.PRIMARY -> scheme.onPrimary
        PixelButtonKind.ACTION -> scheme.onPrimary
        PixelButtonKind.GOLD -> scheme.onSurface
        PixelButtonKind.TONAL -> scheme.onSurface
        PixelButtonKind.DANGER -> PixelColors.Danger
    }
    val border = when (kind) {
        PixelButtonKind.PRIMARY, PixelButtonKind.ACTION -> null
        PixelButtonKind.DANGER -> BorderStroke(1.dp, PixelColors.Danger.copy(alpha = 0.45f))
        PixelButtonKind.GOLD, PixelButtonKind.TONAL -> BorderStroke(1.dp, PixelColors.BorderStrong)
    }
    PixelKitButtonImpl(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        border = border,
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
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pressed) {
        if (pressed && enabled && breathing) {
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        }
    }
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
