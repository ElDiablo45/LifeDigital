package com.dblife.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelColors
import kotlinx.coroutines.delay

/** Ánimo del muñeco según las vidas (Fase 1: sin personalización equipable todavía). */
private enum class Mood { HEALTHY, WORRIED, WEAK, FALLEN }

private fun moodForLives(lives: Int): Mood = when {
    lives <= 0 -> Mood.FALLEN
    lives == 1 -> Mood.WEAK
    lives <= 3 -> Mood.WORRIED
    else -> Mood.HEALTHY
}

/**
 * Muñeco pixel original dibujado desde una rejilla de píxeles con paleta
 * (piel `S`, pelo `H`, ropa `T`/`P`). Capas pensadas para ampliarse en la
 * Fase 5 con pelo/ropa/accesorios equipables.
 *
 * Animaciones:
 * - Respirar: desplazamiento vertical suave e infinito (idle).
 * - Celebrar: al cambiar [celebrateKey] a un valor nuevo > 0 el muñeco salta
 *   un par de veces con los brazos arriba durante ~0,9 s.
 * - Ánimo según vidas: sano → preocupado (cejas) → débil (ojos entrecerrados)
 *   → caído a 0 vidas (ojos X, boca O y cuerpo inclinado).
 */
@Composable
fun PixelCharacter(
    lives: Int,
    celebrateKey: Int,
    modifier: Modifier = Modifier,
) {
    val mood = moodForLives(lives)
    val density = LocalDensity.current
    val jumpPx = with(density) { 18.dp.toPx() }
    val breathePx = with(density) { 3.dp.toPx() }

    // Sin respiración (tests / reducir movimiento) no se crea la transición
    // infinita: su bucle de frames impediría sincronizar la UI en tests.
    val breathPhase = if (LocalPixelBreathing.current) {
        val infinite = rememberInfiniteTransition(label = "respirar")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "faseRespiracion",
        ).value
    } else {
        0f
    }
    // Respiración escalonada por píxeles: 0 → 1 → 2 → 1 → 0 pasos.
    val breathSteps = kotlin.math.round(breathPhase * 2f).toInt()
    val breathOffsetPx = -breathSteps * (breathePx / 2f)

    var celebrating by remember { mutableStateOf(false) }
    var jumpOffsetPx by remember { mutableStateOf(0f) }

    LaunchedEffect(celebrateKey) {
        if (celebrateKey <= 0) return@LaunchedEffect
        celebrating = true
        val up = jumpPx
        // Dos saltitos: arriba → abajo → salto menor → abajo.
        jumpOffsetPx = -up
        delay(180)
        jumpOffsetPx = 0f
        delay(120)
        jumpOffsetPx = -(up * 0.6f)
        delay(160)
        jumpOffsetPx = 0f
        delay(90)
        celebrating = false
    }

    val rows = playerRows(mood = mood, celebrating = celebrating)
    val palette = mapOf(
        'H' to PixelColors.HairBrown,
        'S' to PixelColors.Skin,
        'E' to PixelColors.Ink,
        'X' to PixelColors.Ink,
        'B' to PixelColors.BootsDark,
        'M' to PixelColors.Ink,
        'O' to PixelColors.Ink,
        'T' to PixelColors.ShirtTeal,
        'P' to PixelColors.PantsBrown,
    )

    Canvas(
        modifier = modifier.graphicsLayer {
            translationY = breathOffsetPx + jumpOffsetPx
            if (mood == Mood.FALLEN && !celebrating) rotationZ = -16f
        },
    ) {
        drawPixelGrid(rows, palette)
    }
}

private fun playerRows(mood: Mood, celebrating: Boolean): List<String> {
    val browRow = if (mood == Mood.WORRIED) "..BSSSSSSB.." else "..SSSSSSSS.."
    val eyeRow = when (mood) {
        Mood.FALLEN -> "..SXSSSXS.."
        Mood.WEAK -> "..SSSSSSSS.." // ojos entrecerrados: se dibujan en la fila de la boca
        else -> "..SESSSSES.."
    }
    val weakEyesRow = if (mood == Mood.WEAK) "..SMSSSMSS.." else null
    val mouthRow = when (mood) {
        Mood.HEALTHY -> "..SSMMMMSS.."
        Mood.WORRIED -> "..SSSMMSSSS..".dropLast(1)
        Mood.WEAK -> "..SSSSOSS..."
        Mood.FALLEN -> "..SSSSOSS..."
    }
    val head = mutableListOf(
        "...HHHHHH...",
        "..HHHHHHHH..",
        ".HHHHHHHHHH.",
        ".HHSSSSSSHH.",
        browRow,
        eyeRow,
    )
    if (weakEyesRow != null) {
        // Ojos cerrados/débiles una fila más abajo y boca pequeña debajo.
        head += weakEyesRow
        head += mouthRow
    } else {
        head += "..SSSSSSSS.."
        head += mouthRow
    }
    head += "...SSSSSS..."
    if (celebrating) {
        head += listOf(
            "S.TTTTTTTT.S",
            ".S.TTTTTT.S.",
            "..TTTTTTTT..",
            "..TTTTTTTT..",
        )
    } else {
        head += listOf(
            "..TTTTTTTT..",
            ".TTTTTTTTTT.",
            ".STTTTTTTTS.",
            "..TTTTTTTT..",
        )
    }
    head += listOf(
        "..PPPPPPPP..",
        "..PPP..PPP..",
        "..PPP..PPP..",
        ".BBB....BBB.",
        ".BBB....BBB.",
    )
    return head
}

/**
 * Tendero pixel. Versión oscura para el Mercado negro (capucha morada y
 * parche en un ojo); versión diurna con sombrero de paja para el Mercado.
 */
@Composable
fun PixelShopkeeper(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val hat = if (dark) PixelColors.NightPurple else PixelColors.Sun
    val accent = if (dark) PixelColors.NightPurpleDark else PixelColors.GreenDark
    val rows = listOf(
        ".....XXXX.....",
        "....XXXXXX....",
        "..XXXXXXXXXX..",
        "...SSSSSSSS...",
        if (dark) "...SESSSPSS..." else "...SESSSSES...",
        "...SSSSSSSS...",
        "...SSMMMMSS...",
        "....SSSSSS....",
        "..AAAAAAAAAA..",
        ".AAAAAAAAAAAA.",
        ".SAAAAAAAAAAS.",
        "..AAAAAAAAAA..",
        "..AAAAAAAAAA..",
        "..PPPPPPPPPP..",
        "..PPP....PPP..",
        ".BBB......BBB.",
    )
    val palette = mapOf(
        'X' to hat,
        'S' to PixelColors.Skin,
        'E' to PixelColors.Ink,
        'P' to PixelColors.Ink,
        'M' to PixelColors.Ink,
        'A' to accent,
        'B' to PixelColors.BootsDark,
    )
    Canvas(modifier = modifier) {
        drawPixelGrid(rows, palette)
    }
}
