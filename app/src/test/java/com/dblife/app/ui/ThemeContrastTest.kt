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
 * bordes con significado ≥ 3.0:1 contra el fondo adyacente indicado.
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
        // Blanco sobre el violeta de marca (botón principal).
        assertContraste(
            "Blanco/ShopPurpleTop",
            Color.White, PixelColors.ShopPurpleTop, 4.5,
        )
        // Texto oscuro sobre el verde de acción oscuro.
        assertContraste(
            "Oscuro/VerdeAccionOscuro",
            Color(0xFF06130B), Color(0xFF57D977), 4.5,
        )
        // Borde de tarjeta sobre el fondo de pantalla.
        assertContraste(
            "BorderDark/BgDark",
            PixelColors.BorderDark, PixelColors.BgDark, 3.0,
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
        // Blanco sobre el verde de acción claro.
        assertContraste(
            "Blanco/GreenLight",
            Color.White, PixelColors.GreenLight, 4.5,
        )
        // Dorado oscuro pensado para texto sobre blanco.
        assertContraste(
            "GoldTextLight/Blanco",
            PixelColors.GoldTextLight, blanco, 4.5,
        )
        assertContraste(
            "BorderLight/Blanco",
            PixelColors.BorderLight, blanco, 3.0,
        )
    }
}
