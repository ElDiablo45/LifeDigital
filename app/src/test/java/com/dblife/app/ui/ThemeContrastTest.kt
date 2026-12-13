package com.dblife.app.ui

import androidx.compose.ui.graphics.Color
import com.dblife.app.ui.theme.PixelColors
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.pow

/**
 * Contraste WCAG de los tokens del tema dual oscuro/claro (spec §2 y §5).
 *
 * Helper propio: luminancia relativa sRGB desde los canales de [Color] y
 * ratio de contraste (L1 + 0,05) / (L2 + 0,05). Texto normal ≥ 4.5:1;
 * texto grande e iconos con significado ≥ 3.0:1; bordes con significado
 * ≥ 3.0:1 contra el fondo adyacente indicado.
 *
 * Todos los pares se escriben con tokens `PixelColors` (sin hex duplicados):
 * son los mismos valores que usa `PixelTheme`, de modo que si un token
 * cambia, este test mide el color real de la app.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeContrastTest {

    private fun luminanciaRelative(color: Color): Double {
        fun lineal(canal: Float): Double {
            val c = canal.toDouble()
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lineal(color.red) +
            0.7152 * lineal(color.green) +
            0.0722 * lineal(color.blue)
    }

    private fun ratio(fondo: Color, texto: Color): Double {
        val lFondo = luminanciaRelative(fondo)
        val lTexto = luminanciaRelative(texto)
        val mayor = maxOf(lFondo, lTexto)
        val menor = minOf(lFondo, lTexto)
        return (mayor + 0.05) / (menor + 0.05)
    }

    private fun assertContraste(
        nombre: String,
        texto: Color,
        fondo: Color,
        minimo: Double,
    ) {
        val medido = ratio(texto, fondo)
        assertTrue(
            "$nombre: ratio $medido < $minimo",
            medido >= minimo,
        )
    }

    /**
     * Compone [color] con su alpha real sobre [fondo] (mezcla lineal por
     * canal, como pinta Compose) para medir los tintes translúcidos del
     * Calendario sobre el fondo de pantalla.
     */
    private fun compuesto(color: Color, fondo: Color, alpha: Float): Color =
        Color(
            red = color.red * alpha + fondo.red * (1f - alpha),
            green = color.green * alpha + fondo.green * (1f - alpha),
            blue = color.blue * alpha + fondo.blue * (1f - alpha),
            alpha = 1f,
        )

    @Test
    fun contrasteTemaOscuro() {
        // Texto principal/secundario sobre tarjeta y sobre fondo.
        assertContraste(
            "TextDarkPrimary/CardDark",
            PixelColors.TextDarkPrimary, PixelColors.CardDark, 4.5,
        )
        assertContraste(
            "TextDarkSecondary/CardDark",
            PixelColors.TextDarkSecondary, PixelColors.CardDark, 4.5,
        )
        assertContraste(
            "TextDarkPrimary/BgDark",
            PixelColors.TextDarkPrimary, PixelColors.BgDark, 4.5,
        )
        assertContraste(
            "TextDarkSecondary/BgDark",
            PixelColors.TextDarkSecondary, PixelColors.BgDark, 4.5,
        )
        // Blanco real sobre el primario oscuro (botón principal).
        assertContraste(
            "CardWhite/PrimaryDark",
            PixelColors.CardWhite, PixelColors.PrimaryDark, 4.5,
        )
        // Texto oscuro sobre el verde de acción oscuro.
        assertContraste(
            "GreenActionDarkText/GreenActionDark",
            PixelColors.GreenActionDarkText, PixelColors.GreenActionDark, 4.5,
        )
        // Error como texto sobre tarjeta y onError (BgDark) sobre el error.
        assertContraste(
            "ErrorDark/CardDark",
            PixelColors.ErrorDark, PixelColors.CardDark, 4.5,
        )
        assertContraste(
            "BgDark/ErrorDark",
            PixelColors.BgDark, PixelColors.ErrorDark, 4.5,
        )
        // Tinta sobre el dorado de acción (insignias de nivel/semana).
        assertContraste(
            "Ink/GoldAction",
            PixelColors.Ink, PixelColors.GoldAction, 4.5,
        )
        // Calendario tras M1: el número lleva siempre la tinta primaria
        // sobre el tinte de la celda (alphas reales de CalendarScreen
        // compuestos sobre BgDark); las marcas ✓/✕ van en su color (≥3:1).
        val fondoPerfecto = compuesto(
            PixelColors.GreenActionDark, PixelColors.BgDark, 0.28f,
        )
        val fondoImperfecto = compuesto(
            PixelColors.ErrorDark, PixelColors.BgDark, 0.22f,
        )
        val fondoFuturo = compuesto(
            PixelColors.CardDark, PixelColors.BgDark, 0.7f,
        )
        assertContraste(
            "TextDarkPrimary/FondoPerfectoCalendario",
            PixelColors.TextDarkPrimary, fondoPerfecto, 4.5,
        )
        assertContraste(
            "TextDarkPrimary/FondoImperfectoCalendario",
            PixelColors.TextDarkPrimary, fondoImperfecto, 4.5,
        )
        assertContraste(
            "TextDarkPrimary/CardDarkCalendario",
            PixelColors.TextDarkPrimary, PixelColors.CardDark, 4.5,
        )
        assertContraste(
            "TextDarkPrimary/FondoFuturoCalendario",
            PixelColors.TextDarkPrimary, fondoFuturo, 4.5,
        )
        assertContraste(
            "GreenActionDark/FondoPerfectoCalendario",
            PixelColors.GreenActionDark, fondoPerfecto, 3.0,
        )
        assertContraste(
            "ErrorDark/FondoImperfectoCalendario",
            PixelColors.ErrorDark, fondoImperfecto, 3.0,
        )
        // Borde de tarjeta sobre el fondo de pantalla.
        assertContraste(
            "BorderDark/BgDark",
            PixelColors.BorderDark, PixelColors.BgDark, 3.0,
        )
        // Roles contenedor M3 (Aldea viva Task 2): par sobre-contenedor de
        // cada esquema, con los tokens exactos que asigna PixelTheme.
        assertContraste(
            "onPrimaryContainerDark/primaryContainerDark",
            PixelColors.TextDarkPrimary, PixelColors.CardDarkElevated, 4.5,
        )
        assertContraste(
            "onSecondaryContainerDark/secondaryContainerDark",
            PixelColors.TextDarkPrimary, PixelColors.SecondaryContainerDark, 4.5,
        )
        assertContraste(
            "onTertiaryContainerDark/tertiaryContainerDark",
            PixelColors.Ink, PixelColors.ShopGold, 4.5,
        )
        // Terciario dorado de juego con su tinta oscura (mismo par que las
        // insignias, aquí como rol M3 explícito).
        assertContraste(
            "onTertiaryDark/tertiaryDark",
            PixelColors.Ink, PixelColors.GoldAction, 4.5,
        )
        assertContraste(
            "onErrorContainerDark/errorContainerDark",
            PixelColors.OnErrorContainerDark, PixelColors.ErrorContainerDark, 4.5,
        )
        // onSecondary oscuro por diseño del esquema (BgDark sobre el lila
        // claro; blanco sobre ese lila no llegaría a 4.5:1, ver PixelKit).
        assertContraste(
            "onSecondaryDark/secondaryDark",
            PixelColors.BgDark, PixelColors.SecondaryDark, 4.5,
        )
        // Cristal oscuro (GlassDark = SurfaceDark al 0.92) compuesto sobre
        // la escena nocturna (NightMid, token real del tema).
        val cristalOscuro = compuesto(
            PixelColors.GlassDark, PixelColors.NightMid, PixelColors.GlassDark.alpha,
        )
        assertContraste(
            "TextDarkPrimary/CristalOscuroSobreNightMid",
            PixelColors.TextDarkPrimary, cristalOscuro, 4.5,
        )
        assertContraste(
            "TextDarkSecondary/CristalOscuroSobreNightMid",
            PixelColors.TextDarkSecondary, cristalOscuro, 4.5,
        )
        // Borde del cristal contra la escena detrás y contra su propio
        // cristal (los dos adyacentes del borde de 1 dp).
        assertContraste(
            "BorderDark/NightMidEscena",
            PixelColors.BorderDark, PixelColors.NightMid, 3.0,
        )
        assertContraste(
            "BorderDark/CristalOscuro",
            PixelColors.BorderDark, cristalOscuro, 3.0,
        )
    }

    @Test
    fun contrasteTemaClaro() {
        val blanco = PixelColors.CardWhite
        assertContraste(
            "TextLightPrimary/Blanco",
            PixelColors.TextLightPrimary, blanco, 4.5,
        )
        assertContraste(
            "TextLightSecondary/Blanco",
            PixelColors.TextLightSecondary, blanco, 4.5,
        )
        assertContraste(
            "TextLightSecondary/BgLight",
            PixelColors.TextLightSecondary, PixelColors.BgLight, 4.5,
        )
        // Blanco sobre el violeta de marca claro (botón principal).
        assertContraste(
            "CardWhite/ShopPurpleTop",
            blanco, PixelColors.ShopPurpleTop, 4.5,
        )
        // Blanco sobre el verde de acción claro.
        assertContraste(
            "CardWhite/GreenLight",
            blanco, PixelColors.GreenLight, 4.5,
        )
        // Dorado oscuro pensado para texto sobre blanco opaco (con el
        // valor B2 #8F6200 mide ~5.36:1; ver PixelTheme).
        assertContraste(
            "GoldTextLight/Blanco",
            PixelColors.GoldTextLight, blanco, 4.5,
        )
        // Sobre BgLight el dorado quedó en ~4.85:1 con el valor B2, pero
        // en MarketScreen solo se usa como titular grande (15–16sp Bold
        // en «N monedas»), así que este par se documenta con ≥3.0:1.
        assertContraste(
            "GoldTextLight/BgLight",
            PixelColors.GoldTextLight, PixelColors.BgLight, 3.0,
        )
        // B2 del revisor: dorado claro sobre el cristal claro compuesto
        // sobre NightLow (fondo de escena real del Mercado negro en
        // claro, ALLEY siempre nocturno); con #8F6200 mide ~4.89:1.
        val cristalSobreNightLow = compuesto(
            PixelColors.GlassLight, PixelColors.NightLow, PixelColors.GlassLight.alpha,
        )
        assertContraste(
            "GoldTextLight/CristalClaroSobreNightLow",
            PixelColors.GoldTextLight, cristalSobreNightLow, 4.5,
        )
        // Error como texto sobre blanco y onError (blanco) sobre el error.
        assertContraste(
            "ErrorLight/Blanco",
            PixelColors.ErrorLight, blanco, 4.5,
        )
        assertContraste(
            "CardWhite/ErrorLight",
            blanco, PixelColors.ErrorLight, 4.5,
        )
        // Tinta sobre el dorado de acción (insignias de nivel/semana).
        assertContraste(
            "Ink/GoldAction",
            PixelColors.Ink, PixelColors.GoldAction, 4.5,
        )
        // Calendario tras M1: el número lleva siempre la tinta primaria
        // sobre el tinte de la celda (alphas reales de CalendarScreen
        // compuestos sobre BgLight; en claro el fondo futuro es surfaceVariant
        // = BgLight al 0.7 sobre el mismo BgLight); marcas ✓/✕ ≥3:1.
        val fondoPerfecto = compuesto(
            PixelColors.GreenLight, PixelColors.BgLight, 0.28f,
        )
        val fondoImperfecto = compuesto(
            PixelColors.ErrorLight, PixelColors.BgLight, 0.22f,
        )
        val fondoFuturo = compuesto(
            PixelColors.BgLight, PixelColors.BgLight, 0.7f,
        )
        assertContraste(
            "TextLightPrimary/FondoPerfectoCalendario",
            PixelColors.TextLightPrimary, fondoPerfecto, 4.5,
        )
        assertContraste(
            "TextLightPrimary/FondoImperfectoCalendario",
            PixelColors.TextLightPrimary, fondoImperfecto, 4.5,
        )
        assertContraste(
            "TextLightPrimary/BlancoCalendario",
            PixelColors.TextLightPrimary, blanco, 4.5,
        )
        assertContraste(
            "TextLightPrimary/FondoFuturoCalendario",
            PixelColors.TextLightPrimary, fondoFuturo, 4.5,
        )
        assertContraste(
            "GreenLight/FondoPerfectoCalendario",
            PixelColors.GreenLight, fondoPerfecto, 3.0,
        )
        assertContraste(
            "ErrorLight/FondoImperfectoCalendario",
            PixelColors.ErrorLight, fondoImperfecto, 3.0,
        )
        assertContraste(
            "BorderLight/Blanco",
            PixelColors.BorderLight, blanco, 3.0,
        )
        // Roles contenedor M3 (Aldea viva Task 2): par sobre-contenedor de
        // cada esquema, con los tokens exactos que asigna PixelTheme.
        assertContraste(
            "onPrimaryContainerLight/primaryContainerLight",
            PixelColors.TextLightPrimary, PixelColors.PrimaryContainerLight, 4.5,
        )
        assertContraste(
            "onSecondaryContainerLight/secondaryContainerLight",
            PixelColors.OnSecondaryContainerLight, PixelColors.SecondaryContainerLight, 4.5,
        )
        assertContraste(
            "onTertiaryContainerLight/tertiaryContainerLight",
            PixelColors.Ink, PixelColors.ShopGold, 4.5,
        )
        // Terciario dorado de juego con su tinta oscura (mismo par que las
        // insignias, aquí como rol M3 explícito).
        assertContraste(
            "onTertiaryLight/tertiaryLight",
            PixelColors.Ink, PixelColors.GoldAction, 4.5,
        )
        assertContraste(
            "onErrorContainerLight/errorContainerLight",
            PixelColors.OnErrorContainerLight, PixelColors.ErrorContainerLight, 4.5,
        )
        // Cristal claro (GlassLight = blanco al 0.94) compuesto sobre el
        // cielo diurno (SkyTop, token de escena ya existente).
        val cristalClaro = compuesto(
            PixelColors.GlassLight, PixelColors.SkyTop, PixelColors.GlassLight.alpha,
        )
        assertContraste(
            "TextLightPrimary/CristalClaroSobreSkyTop",
            PixelColors.TextLightPrimary, cristalClaro, 4.5,
        )
        assertContraste(
            "TextLightSecondary/CristalClaroSobreSkyTop",
            PixelColors.TextLightSecondary, cristalClaro, 4.5,
        )
        // Borde del cristal contra la escena detrás y contra su propio
        // cristal (los dos adyacentes del borde de 1 dp).
        assertContraste(
            "BorderLight/SkyTopEscena",
            PixelColors.BorderLight, PixelColors.SkyTop, 3.0,
        )
        assertContraste(
            "BorderLight/CristalClaro",
            PixelColors.BorderLight, cristalClaro, 3.0,
        )
        // M1: corazón vacío en claro sobre el cristal claro compuesto
        // sobre SkyTop. HeartEmpty (#D8C7C0) medía ~1.58:1 ahí;
        // HeartEmptyLight (#9A8B7A, misma familia oscurecida) mide 3.19:1.
        assertContraste(
            "HeartEmptyLight/CristalClaroSobreSkyTop",
            PixelColors.HeartEmptyLight, cristalClaro, 3.0,
        )
        // B1 del revisor (Configuración en claro, sobre el velo): la
        // escena WORKSHOP baja hasta SoilDark y el velo es BgLight al
        // 0.65 (`veilAlpha` de ConfigScreen) sobre ese token; encima va
        // el cristal claro (GlassLight) de los vacíos y de la píldora de
        // SectionTitle. Sin cristal, secundario/acento medían
        // ~3.42:1/~3.51:1 sobre ese velo (zona baja del taller); con
        // cristal miden ~6.6:1/~6.8:1.
        val veloTallerClaro = compuesto(
            PixelColors.BgLight, PixelColors.SoilDark, 0.65f,
        )
        val cristalConfiguracionClaro = compuesto(
            PixelColors.GlassLight, veloTallerClaro, PixelColors.GlassLight.alpha,
        )
        // Vacíos de 15sp: TextLightSecondary (`pixelSecondaryText()` en
        // claro) sobre el cristal de su Surface.
        assertContraste(
            "TextLightSecondary/CristalConfiguracionSobreVeloSoilDark",
            PixelColors.TextLightSecondary, cristalConfiguracionClaro, 4.5,
        )
        // Título de sección: par documentado del acento en claro
        // (`pixelAccentText()` = primary = ShopPurpleTop, 20sp Bold)
        // sobre la píldora de cristal de SectionTitle.
        assertContraste(
            "ShopPurpleTop/CristalConfiguracionSobreVeloSoilDark",
            PixelColors.ShopPurpleTop, cristalConfiguracionClaro, 4.5,
        )
    }

    /**
     * Tienda por rarezas (spec §9): la carta oscura es la misma en ambos
     * temas (degradado `ShopCardTop → ShopCardBottom`), así que los pares
     * se miden una vez contra el extremo claro del degradado, que es el
     * fondo menos favorable para el texto claro/dorado. El chip de rareza
     * lleva la tinta oscura `RarityChipInk` sobre el color de la rareza
     * (la píldora verde «Nuevo» usa el mismo par que el chip Común).
     */
    @Test
    fun contrasteTiendaPorRarezas() {
        assertContraste(
            "RarityChipInk/RarityBasico",
            PixelColors.RarityChipInk, PixelColors.RarityBasico, 4.5,
        )
        assertContraste(
            "RarityChipInk/RarityComun",
            PixelColors.RarityChipInk, PixelColors.RarityComun, 4.5,
        )
        assertContraste(
            "RarityChipInk/RarityRara",
            PixelColors.RarityChipInk, PixelColors.RarityRara, 4.5,
        )
        assertContraste(
            "RarityChipInk/RarityEpica",
            PixelColors.RarityChipInk, PixelColors.RarityEpica, 4.5,
        )
        assertContraste(
            "RarityChipInk/RarityLegendaria",
            PixelColors.RarityChipInk, PixelColors.RarityLegendaria, 4.5,
        )
        // Nombre blanco sobre la carta (extremo claro del degradado).
        assertContraste(
            "CardWhite/ShopCardBottom",
            PixelColors.CardWhite, PixelColors.ShopCardBottom, 4.5,
        )
        // Descripción del detalle sobre la carta.
        assertContraste(
            "TextDarkSecondary/ShopCardBottom",
            PixelColors.TextDarkSecondary, PixelColors.ShopCardBottom, 4.5,
        )
        // Precio dorado sobre la carta (mismo par en claro y en oscuro).
        assertContraste(
            "ShopGold/ShopCardBottom",
            PixelColors.ShopGold, PixelColors.ShopCardBottom, 4.5,
        )
        // Error mostrado dentro del detalle oscuro (mismo en ambos temas).
        assertContraste(
            "ErrorDark/ShopCardBottom",
            PixelColors.ErrorDark, PixelColors.ShopCardBottom, 4.5,
        )
        // Deshabilitado sobre la carta (DarkCardActionButton): ambos
        // tintes son translúcidos, así que se mide el par efectivo
        // compuesto — la píldora sobre el extremo claro de la carta y el
        // texto sobre esa píldora ya compuesta.
        val contenedorDeshabilitado = compuesto(
            PixelColors.ShopCardDisabledContainer,
            PixelColors.ShopCardBottom,
            PixelColors.ShopCardDisabledContainer.alpha,
        )
        val textoDeshabilitado = compuesto(
            PixelColors.ShopCardDisabledContent,
            contenedorDeshabilitado,
            PixelColors.ShopCardDisabledContent.alpha,
        )
        assertContraste(
            "ShopCardDisabledContentEfectivo/ShopCardDisabledContainerEfectivo",
            textoDeshabilitado, contenedorDeshabilitado, 4.5,
        )
    }
}
