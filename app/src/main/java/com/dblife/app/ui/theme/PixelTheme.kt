package com.dblife.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dblife.app.R

/** Paleta cálida de pueblo/granja (original, creada para dbLife). */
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
    val HeartEmpty = Color(0xFF9C7A63)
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
}

/** Fuente pixel verificada con á é í ó ú ü ñ ¡ ¿ (res/font/silkscreen*). */
val PixelFontFamily: FontFamily = FontFamily(
    Font(R.font.silkscreen_regular, FontWeight.Normal),
    Font(R.font.silkscreen_bold, FontWeight.Bold),
)

/**
 * Activa/desactiva las animaciones pixel infinitas (respirar). Por defecto
 * activadas; los tests Robolectric las apagan para poder sincronizar la UI
 * y servirá para un futuro modo de reducir movimiento.
 */
val LocalPixelBreathing = staticCompositionLocalOf { true }

/**
 * Activa el personaje 3D principal (SceneView/Filament). Por defecto activado
 * (emulador y móvil); los tests Robolectric lo apagan porque Filament nativo
 * no corre en JVM: en ese caso se dibuja el muñeco pixel de reserva sin
 * crear ningún Engine.
 */
val LocalUse3DCharacter = staticCompositionLocalOf { true }

/**
 * Tipografía pixel: ningún texto por debajo de 14sp (la fuente pixel
 * pierde legibilidad en tamaños pequeños).
 */
private val PixelTypography = Typography(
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

private val PixelColorScheme = lightColorScheme(
    primary = PixelColors.WoodMid,
    onPrimary = PixelColors.Cream,
    primaryContainer = PixelColors.GoldAction,
    onPrimaryContainer = PixelColors.Ink,
    secondary = PixelColors.GreenAction,
    onSecondary = PixelColors.Cream,
    background = PixelColors.Parchment,
    onBackground = PixelColors.Ink,
    surface = PixelColors.CardBg,
    onSurface = PixelColors.Ink,
    surfaceVariant = PixelColors.WoodPale,
    onSurfaceVariant = PixelColors.WoodDark,
    outline = PixelColors.WoodDark,
    error = PixelColors.ErrorRed,
    onError = PixelColors.Cream,
)

@Composable
fun PixelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PixelColorScheme,
        typography = PixelTypography,
        content = content,
    )
}
