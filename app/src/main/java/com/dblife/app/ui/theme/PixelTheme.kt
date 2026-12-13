package com.dblife.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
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
 * Tokens de color de la app.
 *
 * Los nombres `Pixel*` se conservan como compatibilidad de imports. El
 * esquema de interfaz es el **único oscuro profesional** del spec
 * `2026-12-13-ui-profesional-design.md` §2 (sin tema claro ni seguimiento
 * del sistema): los tokens canónicos limpios son [Background], [Surface],
 * [SurfaceElevated], [Border], [TextPrimary], [TextSecondary], [TextMuted],
 * [Accent], [AccentText], [PriceGold], [Danger] y [Success]; los de rareza
 * se conservan con sus hex del spec anterior y solo tiñen la loseta del
 * icono de tienda (borde + resplandor) y su etiqueta. Las familias de
 * color de los dibujos propios que quedan (iconos de misión/tienda en
 * canvas) se conservan tal cual.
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

    // Texto apagado del esquema único profesional (spec §2): solo para
    // texto grande/pesado (≥14sp bold) o secundario grande; para el resto
    // se usa TextSecondary. Los trazos decorativos de PixelIcons lo siguen
    // usando como gris apagado.
    val TextMuted = Color(0xFF8E8E96)

    // Tienda por rarezas (spec §9, tabla literal del usuario): color del
    // borde + resplandor de la loseta del icono y de la etiqueta de cada
    // rareza en la UI profesional, y la tinta oscura de los chips
    // (≥4.5:1 sobre los cinco colores; verifica ThemeContrastTest).
    val RarityBasico = Color(0xFFC9CBD6)
    val RarityComun = Color(0xFF22C55E)
    val RarityRara = Color(0xFF3B82F6)
    val RarityEpica = Color(0xFFA855F7)
    val RarityLegendaria = Color(0xFFF97316)
    val RarityChipInk = Color(0xFF14100A)

    // ── Esquema único oscuro profesional (spec UI profesional §2) ──
    // Tokens canónicos para código nuevo (Task 2 en adelante). Los pares
    // de texto de este sistema los verifica ThemeContrastTest (≥4.5:1).
    // Nota sobre Border: #262628 sobre Background mide ~1.31:1 y sobre
    // Surface ~1.22:1; es el borde fino decorativo de panel del mockup
    // aprobado (1 dp), no un borde interactivo con significado, por lo
    // que no se le exige el 3.0:1 de los bordes interactivos.
    val Background = Color(0xFF0A0A0B)
    val Surface = Color(0xFF141416)
    val SurfaceElevated = Color(0xFF1B1B1E)
    val Border = Color(0xFF262628)
    val TextPrimary = Color(0xFFF5F5F5)
    val TextSecondary = Color(0xFFA1A1AA)
    // TextMuted (#8E8E96) está definido más arriba, junto a los tokens de
    // tienda: ver su comentario (solo texto grande/pesado).
    val Accent = Color(0xFF2563EB)
    val AccentText = Color(0xFF60A5FA)
    val PriceGold = Color(0xFFFACC15)
    val Danger = Color(0xFFF2555A)
    // Mismo hex que RarityComun por decisión del spec §2 («Nuevo»,
    // completadas): token semántico propio, no alias de rareza.
    val Success = Color(0xFF22C55E)

    // Fondo de la barra inferior pegada (spec §3: #0E0E10, un tono entre
    // Background y Surface para separarla del fondo con el borde fino).
    val BarBackground = Color(0xFF0E0E10)

    // Contenedor de error del esquema único (rol M3 errorContainer):
    // rojo oscuro apagado con texto claro encima, solo interno al tema.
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
 * Esquema único oscuro profesional (spec UI profesional §2): siempre el
 * mismo, sin variante clara ni seguimiento del sistema.
 *
 * Mapeo de roles: [Accent] (#2563EB) es `primary`/`primaryContainer`
 * (botón principal sólido con texto blanco: `onPrimary`/`onPrimaryContainer`,
 * par ≥4.5:1 verificado en ThemeContrastTest); [AccentText] (#60A5FA) es
 * `secondary` (texto e indicadores de acento sobre fondo oscuro, el rol
 * que `pixelAccentText()` ya leía en su rama oscura). El terciario dorado
 * de juego se conserva tal cual hasta la Task 2 ([PriceGold] es el token
 * de precio de tienda, no un rol M3). El borde [Border] (#262628) es el
 * borde fino de panel aprobado en el mockup (decorativo, ~1.3:1).
 */
private val ProfessionalColorScheme = darkColorScheme(
    primary = PixelColors.Accent,
    onPrimary = PixelColors.CardWhite,
    primaryContainer = PixelColors.Accent,
    onPrimaryContainer = PixelColors.CardWhite,
    secondary = PixelColors.AccentText,
    onSecondary = PixelColors.Background,
    secondaryContainer = PixelColors.SurfaceElevated,
    onSecondaryContainer = PixelColors.TextPrimary,
    tertiary = PixelColors.GoldAction,
    onTertiary = PixelColors.Ink,
    tertiaryContainer = PixelColors.ShopGold,
    onTertiaryContainer = PixelColors.Ink,
    background = PixelColors.Background,
    onBackground = PixelColors.TextPrimary,
    surface = PixelColors.Surface,
    onSurface = PixelColors.TextPrimary,
    surfaceVariant = PixelColors.SurfaceElevated,
    onSurfaceVariant = PixelColors.TextSecondary,
    surfaceDim = PixelColors.Background,
    surfaceBright = PixelColors.SurfaceElevated,
    surfaceContainerLowest = PixelColors.Background,
    surfaceContainerLow = PixelColors.Surface,
    surfaceContainer = PixelColors.Surface,
    surfaceContainerHigh = PixelColors.SurfaceElevated,
    surfaceContainerHighest = PixelColors.SurfaceElevated,
    outline = PixelColors.Border,
    outlineVariant = PixelColors.Border,
    error = PixelColors.Danger,
    onError = PixelColors.Background,
    errorContainer = PixelColors.ErrorContainerDark,
    onErrorContainer = PixelColors.OnErrorContainerDark,
    inverseSurface = PixelColors.TextPrimary,
    inverseOnSurface = PixelColors.Background,
    inversePrimary = PixelColors.Accent,
)

@Composable
fun PixelTheme(content: @Composable () -> Unit) {
    // Tema único oscuro profesional: nunca se consulta el tema del sistema;
    // la barra de estado lleva siempre iconos
    // claros sobre el fondo oscuro.
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    if (!view.isInEditMode && activity != null) {
        SideEffect {
            val window = activity.window
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, view)
                .isAppearanceLightStatusBars = false
        }
    }
    MaterialTheme(
        colorScheme = ProfessionalColorScheme,
        typography = SoftTypography,
        shapes = SoftShapes,
        content = content,
    )
}
