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
 * Contraste WCAG del esquema único oscuro profesional (spec UI profesional
 * §2 y §4): ya no existe esquema claro ni seguimiento del sistema, así que
 * los pares claros del tema dual anterior se han retirado (ver informe de
 * la Task 1) y solo se miden los del sistema único.
 *
 * Helper propio: luminancia relativa sRGB desde los canales de [Color] y
 * ratio de contraste (L1 + 0,05) / (L2 + 0,05). Texto normal ≥ 4.5:1.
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

    @Test
    fun contrasteSistemaUnicoProfesional() {
        // Texto primario/secundario sobre surface (#141416) y sobre
        // background (#0A0A0B): títulos/valores y subtítulos del sistema.
        assertContraste(
            "TextPrimary/Surface",
            PixelColors.TextPrimary, PixelColors.Surface, 4.5,
        )
        assertContraste(
            "TextSecondary/Surface",
            PixelColors.TextSecondary, PixelColors.Surface, 4.5,
        )
        assertContraste(
            "TextPrimary/Background",
            PixelColors.TextPrimary, PixelColors.Background, 4.5,
        )
        assertContraste(
            "TextSecondary/Background",
            PixelColors.TextSecondary, PixelColors.Background, 4.5,
        )
    }

    @Test
    fun contrasteAcentoPrecioYError() {
        // Blanco sobre el acento sólido #2563EB (botón principal).
        assertContraste(
            "CardWhite/Accent",
            PixelColors.CardWhite, PixelColors.Accent, 4.5,
        )
        // Texto acento #60A5FA (enlaces, indicadores) sobre el fondo.
        assertContraste(
            "AccentText/Background",
            PixelColors.AccentText, PixelColors.Background, 4.5,
        )
        // Precio amarillo #FACC15 sobre la tarjeta (surface).
        assertContraste(
            "PriceGold/Surface",
            PixelColors.PriceGold, PixelColors.Surface, 4.5,
        )
        // Error #F2555A como texto sobre surface (errores, castigos).
        assertContraste(
            "Danger/Surface",
            PixelColors.Danger, PixelColors.Surface, 4.5,
        )
    }

    /**
     * Tienda por rarezas (spec §9, conservado): la tinta oscura
     * `RarityChipInk` (#14100A) sobre el color de cada rareza, ≥4.5:1 en
     * los cinco pares (medidos en la pasada anterior y re-verificados).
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
    }
}
