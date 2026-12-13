package com.dblife.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.dblife.app.R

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
    // Corazón vacío en claro (M1): misma familia cálida oscurecida a
    // #9A8B7A para superar 3:1 sobre GlassLight (blanco al 0.94) compuesto
    // sobre SkyTop (mide 3.19:1; #D8C7C0 medía ~1.58:1 ahí. Lo verifica
    // ThemeContrastTest). En oscuro se conserva HeartEmpty.
    val HeartEmptyLight = Color(0xFF9A8B7A)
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

    // Tienda por rarezas (spec §9, tabla literal del usuario): color de
    // borde/resplandor y de chip de cada rareza, el degradado casi negro
    // azulado de la carta oscura (mismo en ambos temas) y la tinta oscura
    // de los chips (≥4.5:1 sobre los cinco colores; verifica
    // ThemeContrastTest). El texto blanco y el precio dorado de la carta
    // se miden sobre el extremo claro del degradado (ShopCardBottom).
    val RarityBasico = Color(0xFFC9CBD6)
    val RarityComun = Color(0xFF22C55E)
    val RarityRara = Color(0xFF3B82F6)
    val RarityEpica = Color(0xFFA855F7)
    val RarityLegendaria = Color(0xFFF97316)
    val RarityChipInk = Color(0xFF14100A)
    val ShopCardTop = Color(0xFF12121C)
    val ShopCardBottom = Color(0xFF1B1B2A)

    // Deshabilitado de los botones sobre la carta oscura (DarkCardActionButton
    // de MarketScreen): tintes claros translúcidos para que la píldora y su
    // texto se sigan viendo en ambos temas. Su par efectivo sobre
    // ShopCardBottom lo verifica ThemeContrastTest (mismos valores que
    // antes: blanco al 0.16 de contenedor y al 0.70 de contenido).
    val ShopCardDisabledContainer = CardWhite.copy(alpha = 0.16f)
    val ShopCardDisabledContent = CardWhite.copy(alpha = 0.70f)

    // Rediseño oscuro/claro (spec §2): tokens semánticos por tema. Los de
    // juego existentes arriba se conservan; las pantallas pasan a leer
    // estos tokens y/o MaterialTheme.colorScheme.
    val BgDark = Color(0xFF0D0D17)
    val SurfaceDark = Color(0xFF14121F)
    val CardDark = Color(0xFF1C1A2B)
    val CardDarkElevated = Color(0xFF262238)

    // Desviación del valor de la tabla del spec §2 (#322E4D medía 1.50:1
    // sobre BgDark): aclarado en la misma familia para superar el mínimo
    // 3.0:1 de bordes con significado (ThemeContrastTest lo verifica).
    // Segundo ajuste (Aldea viva Task 2): #6E6A8F medía 2.38:1 contra la
    // escena nocturna NightMid detrás del cristal; aclarado a #8480A0
    // (3.22:1 contra NightMid, 5.13:1 contra BgDark, ratios del test).
    val BorderDark = Color(0xFF8480A0)
    val TextDarkPrimary = Color(0xFFF2F1F8)
    val TextDarkSecondary = Color(0xFFA7A3BC)
    val TextDarkDisabled = Color(0xFF6E6A82)

    /** Primario oscuro del esquema oscuro (botón principal violeta, spec §2). */
    val PrimaryDark = Color(0xFF7C3AED)

    /** Error del esquema oscuro (danger #F2555A del spec §2). */
    val ErrorDark = Color(0xFFF2555A)

    /** Error del esquema claro (danger #C62636 del spec §2). */
    val ErrorLight = Color(0xFFC62636)

    val BgLight = Color(0xFFF4F2FF)

    // Desviación del valor de la tabla del spec §2 (#DDD6F3 medía 1.40:1
    // sobre blanco): oscurecido en la misma familia lavanda para superar
    // el mínimo 3.0:1 de bordes con significado (ThemeContrastTest).
    // Segundo ajuste (Aldea viva Task 2): #8F84B8 medía 1.83:1 contra el
    // cielo SkyTop detrás del cristal; oscurecido a #645C81 (3.32:1 contra
    // SkyTop, 6.20:1 contra blanco, ratios del test).
    val BorderLight = Color(0xFF645C81)
    val TextLightPrimary = Color(0xFF241A38)
    val TextLightSecondary = Color(0xFF5E5480)
    // Ajuste B2 del revisor: #9A6B00 sobre GlassLight compuesto sobre
    // NightLow (Mercado negro en claro) medía ~4.28:1; #8F6200 sube a
    // ~4.89:1 ahí y ~5.36:1 sobre blanco opaco (ThemeContrastTest).
    val GoldTextLight = Color(0xFF8F6200)
    val GreenLight = Color(0xFF2E7D46)

    // Botón verde de acción en oscuro (spec §2): relleno #57D977 con texto
    // oscuro #06130B (10.49:1 verificado en ThemeContrastTest). En claro se
    // usa GreenLight con blanco (5.07:1). Tokens de tema, no hex por pantalla.
    val GreenActionDark = Color(0xFF57D977)
    val GreenActionDarkText = Color(0xFF06130B)

    // Cristal de los paneles «Aldea viva» (Task 2): superficie del tema con
    // el alpha del spec §2 (0.92 oscuro / 0.94 claro), para componer sobre
    // la escena. Tokens de tema, no hex ni alphas sueltos en pantallas.
    val GlassDark = SurfaceDark.copy(alpha = 0.92f)
    val GlassLight = CardWhite.copy(alpha = 0.94f)

    // Roles contenedor M3 claros (Task 2): tintes pálidos de la familia de
    // cada acento (violeta de marca, verde de acción, rojo de peligro); el
    // dorado de juego vive como terciario en ambos temas (GoldAction de
    // base, ShopGold como contenedor, tinta Ink encima en ambos: ver test).
    val PrimaryContainerLight = Color(0xFFEADDFF)
    val SecondaryContainerLight = Color(0xFFD9EEDB)
    val OnSecondaryContainerLight = Color(0xFF1B3A24)
    val ErrorContainerLight = Color(0xFFF9DEDC)
    val OnErrorContainerLight = Color(0xFF410E0B)
    val SurfaceContainerHighLight = Color(0xFFE7E1FF)

    // Roles contenedor M3 oscuros (Task 2): SecondaryDark es el lila claro
    // que ya era `secondary` en el esquema oscuro (onSecondary = BgDark);
    // su contenedor es un violeta apagado de la misma familia.
    val SecondaryDark = Color(0xFFA78BFA)
    val SecondaryContainerDark = Color(0xFF352E5B)
    val ErrorContainerDark = Color(0xFF601410)
    val OnErrorContainerDark = Color(0xFFF9DEDC)
}

/**
 * Sistema único de espaciado de la app (pasada de alineación Task 4).
 *
 * Todas las pantallas usan el mismo margen lateral de pantalla
 * ([ScreenMargin] = 16 dp): a cualquier ancho, títulos, tarjetas, campos y
 * botones empiezan en x = 16 dp y terminan en ancho − 16 dp. Los pasos
 * verticales/horizontales salen de [StepSmall]/[StepMedium]/[StepLarge]
 * (8/12/16 dp) y las alturas de controles son constantes
 * ([ButtonHeight] = 48 dp, [FieldHeight] = 56 dp, píldoras del HUD y barra
 * inferior) para que nada baile entre pantallas ni entre pestañas.
 */
object PixelSpacing {
    /** Margen lateral de pantalla en TODAS las pantallas (16 dp). */
    val ScreenMargin = 16.dp

    /** Paso pequeño: huecos entre etiqueta y campo, entre chips, etc. (8 dp). */
    val StepSmall = 8.dp

    /** Paso medio: separación entre tarjetas/filas (12 dp). */
    val StepMedium = 12.dp

    /** Paso grande: rellenos de tarjeta y huecos de sección (16 dp). */
    val StepLarge = 16.dp

    /** Altura única de los botones de acción (48 dp). */
    val ButtonHeight = 48.dp

    /** Altura única de los campos de texto (56 dp). */
    val FieldHeight = 56.dp

    /** Altura de las píldoras del HUD (corazones/monedas), fila 1 (36 dp). */
    val HudPillHeight = 36.dp

    /** Altura de los chips de la fila 2 del HUD y del contenedor de XP (32 dp). */
    val HudChipHeight = 32.dp

    /**
     * Ritmo de los títulos de sección en Configuración: hueco total superior
     * de 24 dp e inferior de 10 dp. El [androidx.compose.foundation.lazy.LazyColumn]
     * ya aporta 10 dp (`SectionGapBottom`) entre elementos, así que el título
     * solo añade la diferencia arriba ([SectionTitleTopExtra] = 24 − 10 = 14 dp)
     * e inferior queda en los 10 dp del arreglo vertical.
     */
    val SectionGapBottom = 10.dp
    val SectionTitleTopExtra = 14.dp

    /** Hueco final de scroll para que el último elemento no pegue a la barra inferior. */
    val ScrollEndPadding = 24.dp

    /** Altura total fija de la barra inferior (64 dp, sin saltos entre pestañas). */
    val BottomBarHeight = 64.dp

    /** Contenedor del icono de la barra inferior: misma medida en los 4 destinos. */
    val BottomIconWidth = 58.dp
    val BottomIconHeight = 36.dp
}

/**
 * Nunito completa (400/600/700/800/900) en res/font, latin-ext verificada:
 * incluye á é í ó ú ü ñ ¡ ¿. Alias histórico: ya no es una fuente pixel.
 */
val PixelFontFamily: FontFamily = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal),
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
    Font(R.font.nunito_black, FontWeight.Black),
)

/**
 * Activa/desactiva las animaciones infinitas antiguas (respirar). Se conserva
 * por compatibilidad con los tests Robolectric, que la apagan.
 */
val LocalPixelBreathing = staticCompositionLocalOf { true }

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

/**
 * Esquema claro: evolución de la tienda lavanda, refinado con los tokens
 * claros del spec §2 (mismo esqueleto que el esquema anterior).
 */
private val SoftLightColorScheme = lightColorScheme(
    primary = PixelColors.ShopPurpleTop,
    onPrimary = PixelColors.Cream,
    primaryContainer = PixelColors.PrimaryContainerLight,
    onPrimaryContainer = PixelColors.TextLightPrimary,
    secondary = PixelColors.GreenLight,
    onSecondary = PixelColors.CardWhite,
    secondaryContainer = PixelColors.SecondaryContainerLight,
    onSecondaryContainer = PixelColors.OnSecondaryContainerLight,
    tertiary = PixelColors.GoldAction,
    onTertiary = PixelColors.Ink,
    tertiaryContainer = PixelColors.ShopGold,
    onTertiaryContainer = PixelColors.Ink,
    background = PixelColors.BgLight,
    onBackground = PixelColors.TextLightPrimary,
    surface = PixelColors.CardWhite,
    onSurface = PixelColors.TextLightPrimary,
    surfaceVariant = PixelColors.BgLight,
    onSurfaceVariant = PixelColors.TextLightSecondary,
    surfaceContainerLow = PixelColors.BgLight,
    surfaceContainer = PixelColors.SoftLavenderBg,
    surfaceContainerHigh = PixelColors.SurfaceContainerHighLight,
    outline = PixelColors.BorderLight,
    outlineVariant = PixelColors.BorderLight,
    error = PixelColors.ErrorLight,
    onError = PixelColors.CardWhite,
    errorContainer = PixelColors.ErrorContainerLight,
    onErrorContainer = PixelColors.OnErrorContainerLight,
)

/**
 * Esquema oscuro sobrio con acentos de juego (spec §2): base casi negra
 * azulada, tarjetas un paso más claras y violeta de marca como acento.
 */
private val SoftDarkColorScheme = darkColorScheme(
    primary = PixelColors.PrimaryDark,
    onPrimary = PixelColors.CardWhite,
    primaryContainer = PixelColors.CardDarkElevated,
    onPrimaryContainer = PixelColors.TextDarkPrimary,
    secondary = PixelColors.SecondaryDark,
    onSecondary = PixelColors.BgDark,
    secondaryContainer = PixelColors.SecondaryContainerDark,
    onSecondaryContainer = PixelColors.TextDarkPrimary,
    tertiary = PixelColors.GoldAction,
    onTertiary = PixelColors.Ink,
    tertiaryContainer = PixelColors.ShopGold,
    onTertiaryContainer = PixelColors.Ink,
    background = PixelColors.BgDark,
    onBackground = PixelColors.TextDarkPrimary,
    surface = PixelColors.SurfaceDark,
    onSurface = PixelColors.TextDarkPrimary,
    surfaceVariant = PixelColors.CardDark,
    onSurfaceVariant = PixelColors.TextDarkSecondary,
    surfaceContainerLow = PixelColors.SurfaceDark,
    surfaceContainer = PixelColors.CardDark,
    surfaceContainerHigh = PixelColors.CardDarkElevated,
    outline = PixelColors.BorderDark,
    outlineVariant = PixelColors.BorderDark,
    error = PixelColors.ErrorDark,
    onError = PixelColors.BgDark,
    errorContainer = PixelColors.ErrorContainerDark,
    onErrorContainer = PixelColors.OnErrorContainerDark,
)

@Composable
fun PixelTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    if (!view.isInEditMode && activity != null) {
        SideEffect {
            val window = activity.window
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, view)
                .isAppearanceLightStatusBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) SoftDarkColorScheme else SoftLightColorScheme,
        typography = SoftTypography,
        shapes = SoftShapes,
        content = content,
    )
}
