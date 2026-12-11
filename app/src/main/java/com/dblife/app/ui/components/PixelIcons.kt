package com.dblife.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

private fun iconRows(iconKey: String): List<String> = when (iconKey) {
    "leaf" -> listOf(
        "......X",
        "....XXX",
        "...XLXX",
        "..XLXX.",
        ".XLXX..",
        "XLXX...",
        "BX.....",
    )
    "water" -> listOf(
        "...X...",
        "..XLX..",
        "..XLX..",
        ".XLXXX.",
        ".XXXXX.",
        "..XXX..",
        "...X...",
    )
    "book" -> listOf(
        "XXXXXXX",
        "XPPPPPX",
        "XPXPPPX",
        "XPXPPPX",
        "XPPPPPX",
        "XXXXXXX",
        ".......",
    )
    "walk" -> listOf(
        "...XX..",
        "...XX..",
        "...XX..",
        "...XX..",
        ".XXXXX.",
        "XXXXXXX",
        ".......",
    )
    "heart" -> listOf(
        ".XX.XX.",
        "XXXXXXX",
        "XXXXXXX",
        ".XXXXX.",
        "..XXX..",
        "...X...",
        ".......",
    )
    "star" -> listOf(
        "...X...",
        "...X...",
        ".XXXXX.",
        "XXXXXXX",
        ".XXXXX.",
        ".XX.XX.",
        "..X.X..",
    )
    "sun" -> listOf(
        "...X...",
        "XXX.XXX",
        ".XXXXX.",
        ".XLXXX.",
        ".XXXXX.",
        "XXX.XXX",
        "...X...",
    )
    "moon" -> listOf(
        "....XXX",
        "...XXXX",
        "..XXX..",
        "..XX...",
        "..XXX..",
        "...XXXX",
        "....XXX",
    )
    else -> listOf( // Desconocido: estrella por defecto.
        "...X...",
        "...X...",
        ".XXXXX.",
        "XXXXXXX",
        ".XXXXX.",
        ".XX.XX.",
        "..X.X..",
    )
}

private fun iconPalette(iconKey: String): Map<Char, Color> {
    val (main, light) = when (iconKey) {
        "leaf" -> PixelColors.GrassDark to PixelColors.Grass
        "water" -> Color(0xFF2E86DE) to Color(0xFF7EC8E3)
        "book" -> PixelColors.Roof to PixelColors.Cream
        "walk" -> PixelColors.WoodMid to PixelColors.WoodLight
        "heart" -> PixelColors.HeartRed to Color(0xFFFF8FA3)
        "star", "sun" -> PixelColors.CoinGold to PixelColors.CoinLight
        "moon" -> Color(0xFF5B5BD6) to Color(0xFF9B9BE8)
        else -> PixelColors.CoinGold to PixelColors.CoinLight
    }
    return mapOf(
        'X' to main,
        'L' to light,
        'P' to PixelColors.Cream,
        'B' to PixelColors.WoodDark,
    )
}

/** Icono pixel de una misión, dibujado con Canvas desde una rejilla. */
@Composable
fun PixelMissionIcon(iconKey: String, modifier: Modifier = Modifier) {
    val rows = iconRows(iconKey)
    val palette = iconPalette(iconKey)
    Canvas(modifier = modifier) {
        drawPixelGrid(rows, palette)
    }
}

/** Destino de la barra inferior. */
enum class BottomDestination(val label: String) {
    HOME("Inicio"),
    MARKET("Mercado"),
    BLACK_MARKET("Mercado negro"),
}

/** Icono pixel de la barra inferior (casa, puesto, bolsa oscura), sin librería de iconos. */
@Composable
fun PixelBottomIcon(
    destination: BottomDestination,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val main = if (selected) PixelColors.WoodDark else PixelColors.WoodPale
    val alt = if (selected) PixelColors.GoldAction else PixelColors.WoodLight
    val rows: List<String>
    val palette: Map<Char, Color>
    when (destination) {
        BottomDestination.HOME -> {
            rows = listOf(
                "..XXX..",
                ".XXXXX.",
                "XXXXXXX",
                ".XCCCX.",
                ".XCCCX.",
                ".XXXXX.",
                ".......",
            )
            palette = mapOf('X' to main, 'C' to alt)
        }
        BottomDestination.MARKET -> {
            rows = listOf(
                "ABABABA",
                "ABABABA",
                "XXXXXXX",
                ".XXXXX.",
                ".X...X.",
                ".XXXXX.",
                ".......",
            )
            palette = mapOf('X' to main, 'A' to alt, 'B' to main)
        }
        BottomDestination.BLACK_MARKET -> {
            rows = listOf(
                "....X..",
                "...XXX.",
                "..X.X..",
                "..XXXXX",
                ".XXXXXXX",
                ".XXXXXXX",
                "..XXXXX",
            )
            palette = mapOf('X' to if (selected) PixelColors.NightPurple else main)
        }
    }
    Canvas(modifier = modifier) {
        drawPixelGrid(rows, palette)
    }
}
