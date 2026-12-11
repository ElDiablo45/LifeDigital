package com.dblife.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.ui.theme.LocalUse3DCharacter
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.math.Position
import io.github.sceneview.node.Node
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader

/** Modelo del personaje principal 3D: KayKit Adventurers «Rogue» (CC0), con 84 animaciones embebidas. */
const val KAYKIT_ROGUE_MODEL = "models/Rogue.glb"

/** Nodos del glTF que se ocultan para un personaje sencillo, sin armas ni capa. */
private val HiddenModelNodeNames = setOf(
    "knife",
    "knife_offhand",
    "1h_crossbow",
    "2h_crossbow",
    "throwable",
    "rogue_cape",
)

/** Oculta recursivamente los nodos de armas/accesorio indicados por nombre glTF. */
private fun Node.hideSimpleCharacterNodes() {
    if (name?.lowercase() in HiddenModelNodeNames) isVisible = false
    childNodes.forEach { it.hideSimpleCharacterNodes() }
}

/**
 * Personaje principal 3D (SceneView/Filament): personaje glTF animado dentro
 * de Compose, montado en Inicio sobre el fondo de pueblo/granja.
 *
 * **RETIRADO de Inicio el 2026-12-11 por decisión del usuario:** este archivo
 * y el asset del modelo quedan en el repo SIN USAR (apartados). No debe
 * montarse en ninguna pantalla hasta retomar el tema del avatar; Inicio
 * muestra solo el fondo de pueblo y el HUD.
 * - `animationName`/`animationLoop`: animación glTF a reproducir («Idle»,
 *   «Jump_Idle», «Hit_A», «Death_A», «Lie_Idle», …) y si va en bucle.
 * - `fallbackLives`/`fallbackCelebrateKey`: estado que recibe el muñeco
 *   pixel de reserva (carga del modelo o 3D desactivado).
 * - Superficie con transparencia (`TextureSurface` + `isOpaque = false`) para
 *   componerlo sobre el fondo de la pantalla (el cielo del juego).
 * - Si `LocalUse3DCharacter` es falso (tests Robolectric, donde Filament
 *   nativo no corre en JVM), se dibuja directamente el muñeco pixel SIN
 *   crear ningún Engine de Filament.
 * - Mientras el modelo carga (o si falla), se dibuja el muñeco pixel como
 *   marcador de posición: la pantalla nunca queda vacía.
 * - Encuadre fijo: cámara por defecto sin manipulador y `autoFitContent =
 *   false`. Con la escala 1,35 usada en la prueba aislada el personaje
 *   ocupaba solo ~43 % del alto en reposo; con 2,3 ocupa ~73 % del alto que
 *   le da Inicio, con margen para el salto de «Jump_Idle». En «Lie_Idle» el
 *   cuerpo queda tumbado a lo largo de la profundidad (eje -Z del modelo),
 *   no en horizontal, así que cabeza y pies no se recortan por los lados.
 */
@Composable
fun Scene3DCharacter(
    animationName: String,
    animationLoop: Boolean = true,
    fallbackLives: Int = 5,
    fallbackCelebrateKey: Int = 0,
    modifier: Modifier = Modifier,
) {
    // Sin 3D (Robolectric): muñeco pixel directo, sin tocar Filament.
    if (!LocalUse3DCharacter.current) {
        PixelCharacter(
            lives = fallbackLives,
            celebrateKey = fallbackCelebrateKey,
            modifier = modifier,
        )
        return
    }

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val instance = rememberModelInstance(modelLoader, KAYKIT_ROGUE_MODEL)

    Box(modifier = modifier) {
        if (instance == null) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PixelCharacter(
                    lives = fallbackLives,
                    celebrateKey = fallbackCelebrateKey,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Cargando personaje 3D…",
                    color = Color(0xFF9FB0C0),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                )
            }
        } else {
            SceneView(
                modifier = Modifier.fillMaxSize(),
                surfaceType = SurfaceType.TextureSurface,
                engine = engine,
                modelLoader = modelLoader,
                isOpaque = false,
                autoFitContent = false,
                cameraManipulator = null,
            ) {
                ModelNode(
                    modelInstance = instance,
                    autoAnimate = false,
                    animationName = animationName,
                    animationLoop = animationLoop,
                    scaleToUnits = 2.3f,
                    centerOrigin = Position(0f, -0.5f, 0f),
                    // Tumbado, el cuerpo se extiende en profundidad y asoma
                    // por debajo del escenario: se levanta dentro del encuadre.
                    position = if (animationName == "Lie_Idle" || animationName == "Death_A") {
                        Position(0f, 0.45f, 0f)
                    } else {
                        Position(0f, 0f, 0f)
                    },
                    apply = { hideSimpleCharacterNodes() },
                )
            }
        }
    }
}
