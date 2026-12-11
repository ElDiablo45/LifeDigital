package com.dblife.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Paleta cálida de pueblo/granja y de tienda móvil (arte original para dbLife).
 *
 * Los nombres `Pixel*` se conservan como compatibilidad de imports: la UI ya
 * no dibuja píxeles ni usa la fuente pixel; el acabado es el de una tienda de
 * juego móvil (morado vibrante, dorado, verde y tarjetas claras).
 */
object PixelColors {
    val SkyTop = Color(0xFF7EC8E3)
    val SkyMid = Color(0xFFA8DCF0)
    val SkyLow = Color(0xFFFFE3B3)
    val NightTop = Color(0xFF1E2545)
    val NightMid = Color(0xFF2E3358)
    val NightLow = Color(0xFF4A4A6B)
    val Sun = Color(0xFFFFD23F)
    val SunLight = Color(0xFFFFEC8B)
    val Cloud = Color(0xFFFFFFFF)
    val Moon = Color(0xFFF4F1DE)
    val Grass = Color(0xFF7BC950)
    val GrassDark = Color(0xFF4E944F)
    val GrassPalette = Color(0xFF98D97A)
    val Soil = Color(0xFF8B5A2B)
    val SoilDark = Color(0xFF6B3F22)
    val WoodDark = Color(0xFF5D3A1A)
    val WoodMid = Color(0xFF8B5A2B)
    val WoodLight = Color(0xFFC48A4A)
    val WoodPale = Color(0xFFE8B87A)
    val Cream = Color(0xFFFFF3D6)
    val Parchment = Color(0xFFFFEDC2)
    val CardBg = Color(0xFFFFF8E7)
    val Roof = Color(0xFFB8543A)
    val RoofDark = Color(0xFF8E3B28)
    val HouseWall = Color(0xFFFFE8C9)
    val Window = Color(0xFFFFD23F)
    val Ink = Color(0xFF3E2723)
    val HeartRed = Color(0xFFE63946)
    val HeartDark = Color(0xFFB91E2E)
    val HeartEmpty = Color(0xFFD8C7C0)
    val CoinGold = Color(0xFFFFC93C)
    val CoinLight = Color(0xFFFFEC8B)
    val CoinDark = Color(0xFFB8860B)
    val GreenAction = Color(0xFF4E944F)
    val GreenDark = Color(0xFF386B38)
    val GoldAction = Color(0xFFF2B234)
    val Skin = Color(0xFFFFC99B)
    val SkinDark = Color(0xFFE8A87C)
    val HairBrown = Color(0xFF6B3F22)
    val ShirtTeal = Color(0xFF2A9D8F)
    val ShirtDark = Color(0xFF1F7A6E)
    val PantsBrown = Color(0xFF7A4A21)
    val BootsDark = Color(0xFF4A2E17)
    val NightPurple = Color(0xFF3D2C5A)
    val NightPurpleDark = Color(0xFF241A38)
    val ErrorRed = Color(0xFFB91E2E)
    val DisabledBg = Color(0xFFCFC4B0)
    val DisabledInk = Color(0xFF7A6A58)

    // Lenguaje de tienda móvil (fondo morado, píldoras, dorado y verde).
    val ShopPurpleTop = Color(0xFF6C2BD9)
    val ShopPurpleBottom = Color(0xFF4C1D95)
    val ShopPurpleDark = Color(0xFF2A0E5C)
    val ShopPurpleDeep = Color(0xFF1B0738)
    val ShopGold = Color(0xFFF6C445)
    val ShopGoldDark = Color(0xFFB8860B)
    val ShopGreenTop = Color(0xFF7ED957)
    val ShopGreenBottom = Color(0xFF3FA34D)
    val SoftLavenderBg = Color(0xFFF2EFFF)
    val CardWhite = Color(0xFFFFFFFF)
    val InkSoft = Color(0xFF4A3560)
    val TextMuted = Color(0xFF7A6A8A)
}

/**
 * Alias histórico: ya no es una fuente pixel. Todo el texto usa la tipografía
 * del sistema (`FontFamily.Default`, Roboto), que incluye á é í ó ú ü ñ ¡ ¿.
 */
val PixelFontFamily: FontFamily = FontFamily.Default

/**
 * Activa/desactiva las animaciones infinitas antiguas (respirar). Se conserva
 * por compatibilidad con los tests Robolectric, que la apagan.
 */
val LocalPixelBreathing = staticCompositionLocalOf { true }

/**
 * Activa el personaje 3D principal (SceneView/Filament). El componente 3D
 * sigue apartado y sin montar en ninguna pantalla; los tests lo apagan.
 */
val LocalUse3DCharacter = staticCompositionLocalOf { true }

/** Esquinas generosas de tienda móvil para los componentes Material. */
private val SoftShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val SoftTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 28.sp, lineHeight = 34.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 26.sp, lineHeight = 32.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 30.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 15.sp, lineHeight = 20.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 22.sp, lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 20.sp, lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 17.sp, lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 15.sp, lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 14.sp, lineHeight = 18.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 14.sp, lineHeight = 18.sp,
    ),
)

private val SoftColorScheme = lightColorScheme(
    primary = PixelColors.ShopPurpleTop,
    onPrimary = PixelColors.Cream,
    primaryContainer = PixelColors.GoldAction,
    onPrimaryContainer = PixelColors.Ink,
    secondary = PixelColors.GreenAction,
    onSecondary = PixelColors.Cream,
    background = PixelColors.Parchment,
    onBackground = PixelColors.Ink,
    surface = PixelColors.CardWhite,
    onSurface = PixelColors.Ink,
    surfaceVariant = PixelColors.SoftLavenderBg,
    onSurfaceVariant = PixelColors.InkSoft,
    outline = PixelColors.ShopGoldDark,
    error = PixelColors.ErrorRed,
    onError = PixelColors.Cream,
)

@Composable
fun PixelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SoftColorScheme,
        typography = SoftTypography,
        shapes = SoftShapes,
        content = content,
    )
}
