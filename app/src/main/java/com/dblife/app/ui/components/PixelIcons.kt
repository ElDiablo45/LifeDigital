package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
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

// ---------------------------------------------------------------------------
// Iconos de misión.
// ---------------------------------------------------------------------------

/**
 * Icono de línea fina de una misión (Lucide como vector drawables locales).
 * Tint neutro del tema por defecto (`onSurfaceVariant`); el llamante puede
 * pasar uno explícito (p. ej. blanco sobre la loseta de una misión
 * completada en Inicio).
 * Clave desconocida: estrella de línea (`ic_lucide_star`), misma que `star`.
 */
@Composable
fun PixelMissionIcon(
    iconKey: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val drawable = when (iconKey) {
        "leaf" -> R.drawable.ic_lucide_sprout
        "water" -> R.drawable.ic_lucide_droplet
        "book" -> R.drawable.ic_lucide_book_open
        "walk" -> R.drawable.ic_lucide_footprints
        "heart" -> R.drawable.ic_lucide_heart
        "star" -> R.drawable.ic_lucide_star
        "sun" -> R.drawable.ic_lucide_sun
        "moon" -> R.drawable.ic_lucide_moon
        else -> R.drawable.ic_lucide_star
    }
    Icon(
        painter = painterResource(drawable),
        contentDescription = null,
        tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

// ---------------------------------------------------------------------------
// Iconos de tienda.
// ---------------------------------------------------------------------------

/**
 * Tinte (token del tema) del icono de librería de cada objeto sustituido:
 * el color que ya dominaba en el dibujo propio de esa clave.
 */
private fun shopLibraryTint(iconKey: String): Color = PixelColors.TextPrimary

/**
 * Icono suave de un objeto del mercado (clave del `ShopCatalog` o
 * `flower_pot`). Clave desconocida: escudo azul propio por defecto (el
 * `else` del Canvas; la clave `shield` ya no pasa por ahí).
 *
 * Los objetos con equivalente directo en Lucide (drawables locales
 * `ic_lucide_shield`, `ic_lucide_hourglass`, `ic_lucide_coffee`,
 * `ic_lucide_sprout`, `ic_lucide_umbrella`, `ic_lucide_flask_conical`,
 * `ic_lucide_tent`, `ic_lucide_dices`, `ic_lucide_backpack`,
 * `ic_lucide_hard_hat` (`knight`)) se dibujan
 * con `Icon(painterResource(...))` en línea fina blanca en el MISMO hueco
 * (misma clave, mismo tamaño y loseta del llamante, early-return arriba);
 * el resto (botas, maceta y atuendos sin equivalente claro) sigue con
 * vectorial propio.
 */
@Composable
fun PixelShopIcon(iconKey: String, modifier: Modifier = Modifier) {
    val libraryIcon = when (iconKey) {
        "shield" -> R.drawable.ic_lucide_shield
        "hourglass" -> R.drawable.ic_lucide_hourglass
        "coffee" -> R.drawable.ic_lucide_coffee
        "mystery_seed" -> R.drawable.ic_lucide_sprout
        "streak_umbrella" -> R.drawable.ic_lucide_umbrella
        "life_flask" -> R.drawable.ic_lucide_flask_conical
        "camping_day" -> R.drawable.ic_lucide_tent
        "dice" -> R.drawable.ic_lucide_dices
        "backpack" -> R.drawable.ic_lucide_backpack
        "knight" -> R.drawable.ic_lucide_hard_hat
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
                // Escudo propio de reserva para claves desconocidas
                // («shield» ya sale por el early-return de librería).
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

/**
 * Galería cerrada de iconos para objetos propios de tienda (BD v10): son las
 * mismas claves que valida el repositorio en
 * `ShopCatalog.customIconKeys`, en el orden del spec (misión, serie y los
 * Lucide previstos), con su etiqueta visible en español para la rejilla del
 * editor en Configuración.
 */
val CustomShopIconCatalog: List<MissionIconDef> = listOf(
    MissionIconDef("leaf", "Hoja"),
    MissionIconDef("water", "Agua"),
    MissionIconDef("book", "Libro"),
    MissionIconDef("walk", "Paseo"),
    MissionIconDef("heart", "Corazón"),
    MissionIconDef("star", "Estrella"),
    MissionIconDef("sun", "Sol"),
    MissionIconDef("moon", "Luna"),
    MissionIconDef("dice", "Dado"),
    MissionIconDef("hourglass", "Reloj"),
    MissionIconDef("coffee", "Café"),
    MissionIconDef("light_boots", "Botas"),
    MissionIconDef("mystery_seed", "Semilla"),
    MissionIconDef("shield", "Escudo"),
    MissionIconDef("streak_umbrella", "Paraguas"),
    MissionIconDef("life_flask", "Frasco"),
    MissionIconDef("camping_day", "Acampada"),
    MissionIconDef("flower_pot", "Maceta"),
    MissionIconDef("gem", "Gema"),
    MissionIconDef("sparkles", "Destellos"),
    MissionIconDef("sword", "Espada"),
    MissionIconDef("key", "Llave"),
    MissionIconDef("gift", "Regalo"),
)

/** Etiqueta en español de un icono de la galería de objetos propios. */
fun customShopIconLabel(iconKey: String): String =
    CustomShopIconCatalog.firstOrNull { it.key == iconKey }?.label ?: "Estrella"

/** Drawable Lucide de cada clave de la galería (null si va por el Canvas). */
private fun customShopLibraryIcon(iconKey: String): Int? = when (iconKey) {
    "leaf", "mystery_seed" -> R.drawable.ic_lucide_sprout
    "water" -> R.drawable.ic_lucide_droplet
    "book" -> R.drawable.ic_lucide_book_open
    "walk" -> R.drawable.ic_lucide_footprints
    "heart" -> R.drawable.ic_lucide_heart
    "star" -> R.drawable.ic_lucide_star
    "sun" -> R.drawable.ic_lucide_sun
    "moon" -> R.drawable.ic_lucide_moon
    "dice" -> R.drawable.ic_lucide_dices
    "hourglass" -> R.drawable.ic_lucide_hourglass
    "coffee" -> R.drawable.ic_lucide_coffee
    "shield" -> R.drawable.ic_lucide_shield
    "streak_umbrella" -> R.drawable.ic_lucide_umbrella
    "life_flask" -> R.drawable.ic_lucide_flask_conical
    "camping_day" -> R.drawable.ic_lucide_tent
    "gem" -> R.drawable.ic_lucide_gem
    "sparkles" -> R.drawable.ic_lucide_sparkles
    "sword" -> R.drawable.ic_lucide_sword
    "key" -> R.drawable.ic_lucide_key
    "gift" -> R.drawable.ic_lucide_gift
    else -> null
}

/**
 * Icono de un objeto propio de tienda en cualquier contexto (rejilla del
 * editor, filas de Configuración): las claves con equivalente Lucide se
 * tiñen con [tint] (por defecto el neutro del tema); `light_boots` y
 * `flower_pot` conservan su dibujo propio a color de [PixelShopIcon].
 */
@Composable
fun PixelShopGalleryIcon(
    iconKey: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val libraryIcon = customShopLibraryIcon(iconKey)
    if (libraryIcon != null) {
        Icon(
            painter = painterResource(libraryIcon),
            contentDescription = null,
            tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
        return
    }
    PixelShopIcon(iconKey = iconKey, modifier = modifier)
}

/**
 * Destino de la barra inferior. [label] es la etiqueta visible y el
 * `contentDescription` exacto. El enum conserva su nombre interno
 * `BLACK_MARKET`; el nombre visible es «Contrabando» (spec UI profesional).
 * «Inventario» va entre Contrabando y Perfil, con el icono Lucide
 * `ic_lucide_backpack`.
 */
enum class BottomDestination(val label: String) {
    HOME("Inicio"),
    MARKET("Mercado"),
    BLACK_MARKET("Contrabando"),
    INVENTORY("Inventario"),
    PROFILE("Perfil");

    companion object {
        /**
         * Orden VISUAL de la barra inferior: Contrabando · Mercado · Inicio ·
         * Inventario · Perfil. Es una lista aparte a propósito: el shell
         * persiste el ordinal del enum en saved-state, así que reordenar las
         * constantes rompería la restauración; el destino inicial sigue
         * siendo HOME (ordinal 0) y cada `label` sigue siendo el
         * `contentDescription` exacto de su item.
         */
        val orderedForBar: List<BottomDestination> = listOf(
            BLACK_MARKET,
            MARKET,
            HOME,
            INVENTORY,
            PROFILE,
        )

        /**
         * Destinos que llevan candado mientras hay un castigo pendiente
         * (bloqueo por castigo): Mercado, Contrabando y Perfil. Inicio nunca
         * (es donde se completa el castigo) e Inventario nunca (sigue
         * disponible por si hay un objeto para anularlo o protegerse).
         */
        val lockedWhilePunishmentPending: Set<BottomDestination> = setOf(
            BLACK_MARKET,
            MARKET,
            PROFILE,
        )
    }
}

/**
 * Nombre en español (minúsculas) de un día de la semana ISO
 * (1 = lunes … 7 = domingo), para los textos de programación de la UI.
 * Fuera de rango devuelve «lunes», el defecto histórico.
 */
internal fun weekdayNameInSpanish(weekday: Int): String = when (weekday) {
    1 -> "lunes"
    2 -> "martes"
    3 -> "miércoles"
    4 -> "jueves"
    5 -> "viernes"
    6 -> "sábado"
    7 -> "domingo"
    else -> "lunes"
}

/** Nombre del día siguiente al de edición (7 domingo → 1 lunes). */
internal fun nextWeekdayNameInSpanish(weekday: Int): String =
    weekdayNameInSpanish(if (weekday in 1..7) weekday % 7 + 1 else 1)

/**
 * Marca ✓ mínima del kit (mismo trazo redondeado que el resto de la familia):
 * «completada» y «día perfecto» se distinguen también por forma, no solo por
 * color. El llamante decide el color (token del tema).
 */
@Composable
fun PixelCheckIcon(
    modifier: Modifier = Modifier,
    color: Color = PixelColors.Success,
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
    color: Color = PixelColors.Danger,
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

/**
 * Candado Lucide de línea fina (`ic_lucide_lock`): marca de bloqueo por
 * castigo pendiente en la pantalla de bloqueo del shell y en las tarjetas
 * de misión bloqueadas de Inicio. Decorativo por defecto (la pantalla de
 * bloqueo y la tarjeta ya anuncian el bloqueo con su texto visible).
 */
@Composable
fun PixelLockIcon(
    modifier: Modifier = Modifier,
    tint: Color = PixelColors.Danger,
) {
    Icon(
        painter = painterResource(R.drawable.ic_lucide_lock),
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}

/**
 * Icono de la barra inferior: Lucide de línea fina como vector drawables
 * locales (`ic_lucide_home`, `ic_lucide_store`, `ic_lucide_moon`,
 * `ic_lucide_backpack`, `ic_lucide_user`), en blanco si el destino está activo y en gris
 * secundario si no. Decorativo: la etiqueta visible y el nombre accesible
 * de cada destino («Inicio», «Mercado», «Contrabando», «Inventario»,
 * «Perfil») viven en la semántica del item de la barra, no aquí.
 *
 * Con [locked] (castigo pendiente) el icono del destino se sustituye por el
 * candado Lucide (`ic_lucide_lock`) en rojo de error y la semántica lleva
 * además la descripción «Bloqueado» en el propio icono: el
 * `contentDescription` del item sigue siendo solo la etiqueta del destino.
 */
@Composable
fun PixelBottomIcon(
    destination: BottomDestination,
    selected: Boolean,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
) {
    val drawable = if (locked) {
        R.drawable.ic_lucide_lock
    } else {
        when (destination) {
            BottomDestination.HOME -> R.drawable.ic_lucide_home
            BottomDestination.MARKET -> R.drawable.ic_lucide_store
            BottomDestination.BLACK_MARKET -> R.drawable.ic_lucide_moon
            BottomDestination.INVENTORY -> R.drawable.ic_lucide_backpack
            BottomDestination.PROFILE -> R.drawable.ic_lucide_user
        }
    }
    Icon(
        painter = painterResource(drawable),
        contentDescription = if (locked) "Bloqueado" else null,
        tint = when {
            locked -> PixelColors.Danger
            selected -> PixelColors.TextPrimary
            else -> PixelColors.TextSecondary
        },
        modifier = modifier,
    )
}

/**
 * Icono coherente del atuendo equipado en Perfil: cada clase tiene su propio
 * icono de línea Lucide (`rogue` → camiseta/capa ligera, `knight` → escudo,
 * `barbarian` → espada, `mage` → destellos), evitando el mismo icono
 * genérico para todos.
 */
@Composable
fun PixelOutfitIcon(
    clothesKey: String,
    modifier: Modifier = Modifier,
    tint: Color = PixelColors.TextPrimary,
) {
    val drawable = when (clothesKey) {
        "knight" -> R.drawable.ic_lucide_shield
        "barbarian" -> R.drawable.ic_lucide_sword
        "mage" -> R.drawable.ic_lucide_sparkles
        else -> R.drawable.ic_lucide_shirt
    }
    Icon(
        painter = painterResource(drawable),
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}

/**
 * Icono coherente del accesorio equipado en Perfil: `backpack` y `flower_pot`
 * usan Lucide puro (`ic_lucide_backpack` / `ic_lucide_sprout`); otros
 * accesorios como `hat` aplanan su silueta vectorial al tinte monocromo del
 * tema para no romper la estética oscura profesional.
 */
@Composable
fun PixelAccessoryIcon(
    accessoryKey: String,
    iconKey: String,
    modifier: Modifier = Modifier,
    tint: Color = PixelColors.TextPrimary,
) {
    val libraryIcon = when (accessoryKey) {
        "backpack" -> R.drawable.ic_lucide_backpack
        "flower_pot" -> R.drawable.ic_lucide_sprout
        else -> null
    }
    if (libraryIcon != null) {
        Icon(
            painter = painterResource(libraryIcon),
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
        return
    }
    Box(
        modifier = modifier.graphicsLayer {
            colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
        },
    ) {
        PixelShopIcon(iconKey = iconKey, modifier = Modifier.fillMaxSize())
    }
}
