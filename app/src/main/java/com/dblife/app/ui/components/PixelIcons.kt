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

/**
 * Icono pixel de un objeto del mercado (clave del [com.dblife.app.domain.ShopCatalog]
 * o `flower_pot`), dibujado con [drawPixelGrid] como los iconos de misión:
 * escalado sin suavizado, píxeles cuadrados. Clave desconocida: escudo dorado
 * por defecto.
 */
@Composable
fun PixelShopIcon(iconKey: String, modifier: Modifier = Modifier) {
    val (rows, palette) = shopIconDef(iconKey)
    Canvas(modifier = modifier) {
        drawPixelGrid(rows, palette)
    }
}

private fun shopIconDef(iconKey: String): Pair<List<String>, Map<Char, Color>> = when (iconKey) {
    // Dado del destino: cara con 4 puntos en las esquinas.
    "dice" -> listOf(
        "XXXXXXX",
        "XPXPXPX",
        "XPPPPPX",
        "XPPPPPX",
        "XPPPPPX",
        "XPXPXPX",
        "XXXXXXX",
    ) to mapOf('X' to PixelColors.Ink, 'P' to PixelColors.Cream)

    // Reloj de arena: marco de madera y arena dorada estrechándose al centro.
    "hourglass" -> listOf(
        "BBBBBBB",
        ".BSSSB.",
        "..SSS..",
        "...S...",
        "..SSS..",
        ".BSSSB.",
        "BBBBBBB",
    ) to mapOf('B' to PixelColors.WoodDark, 'S' to PixelColors.CoinGold)

    // Café del granjero: taza con asa y vapor en dos columnas.
    "coffee" -> listOf(
        ".X...X.",
        ".X...X.",
        "..X.X..",
        "XXXXXXX",
        "XPPPPXX",
        "XPPPPXX",
        ".XXXXX.",
    ) to mapOf('X' to PixelColors.Roof, 'P' to PixelColors.Cream)

    // Botas ligeras: bota de perfil con suela oscura.
    "light_boots" -> listOf(
        "..XX...",
        "..XLX..",
        "..XLX..",
        "..XLXXX",
        "..XXXXX",
        ".XXXXXX",
        "BBBBBBB",
    ) to mapOf(
        'X' to PixelColors.WoodMid,
        'L' to PixelColors.WoodLight,
        'B' to PixelColors.BootsDark,
    )

    // Semilla misteriosa: brote verde sobre semilla de tierra.
    "mystery_seed" -> listOf(
        "..G.G..",
        "GGGGGGG",
        "..SSS..",
        ".BBBBB.",
        "BBBBBBB",
        "BBLBBBB",
        ".BBBBB.",
    ) to mapOf(
        'G' to PixelColors.GrassDark,
        'S' to PixelColors.Grass,
        'B' to PixelColors.Soil,
        'L' to PixelColors.WoodLight,
    )

    // Escudo: escudo azul con borde dorado y brillo.
    "shield" -> listOf(
        "..BBB..",
        ".BSSSB.",
        "BSLSSSB",
        "BSLSSSB",
        ".BSSSB.",
        "..BSB..",
        "...B...",
    ) to mapOf(
        'B' to PixelColors.CoinDark,
        'S' to Color(0xFF6FA8DC),
        'L' to Color(0xFFBFE3FF),
    )

    // Paraguas de racha: cúpula con paneles, mástil largo y gancho.
    "streak_umbrella" -> listOf(
        "...UU...",
        ".UUUUUU.",
        "UUUUUUUU",
        "ULULULUL",
        "...HH...",
        "...HH...",
        "...HH...",
        "..HH....",
    ) to mapOf(
        'U' to PixelColors.ShirtTeal,
        'L' to Color(0xFF7FD1C5),
        'H' to PixelColors.WoodDark,
    )

    // Frasco de vida: botella con líquido rojo.
    "life_flask" -> listOf(
        "..BBB..",
        "..BGB..",
        "..BGB..",
        ".BGGGB.",
        "BGRRRGB",
        "BRRRRRB",
        ".BBBBB.",
    ) to mapOf(
        'B' to PixelColors.WoodDark,
        'G' to Color(0xFF8FD8C8),
        'R' to PixelColors.HeartRed,
    )

    // Día de acampada: tienda con puerta oscura.
    "camping_day" -> listOf(
        "...T...",
        "..TTT..",
        ".TTTTT.",
        "TTTTTTT",
        "TTDDDTT",
        "TDDDDDT",
        "TDDDDDT",
    ) to mapOf(
        'T' to PixelColors.Roof,
        'D' to PixelColors.WoodDark,
        'M' to PixelColors.Moon,
    )

    // Maceta (flower_pot): flor rosa con hojas en maceta de barro.
    "flower_pot" -> listOf(
        ".X.X.X.",
        "..XXX..",
        ".S.S.S.",
        ".BBBBB.",
        "BBBBBBB",
        ".BBBBB.",
        ".BBBBB.",
    ) to mapOf(
        'X' to Color(0xFFFF8FA3),
        'S' to PixelColors.GrassDark,
        'B' to PixelColors.Roof,
    )

    else -> shopIconDef("shield")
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
