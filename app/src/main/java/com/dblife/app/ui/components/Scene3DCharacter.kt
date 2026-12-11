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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.math.Position
import io.github.sceneview.node.Node
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader

/** Modelo de la espiga 3D: KayKit Adventurers «Rogue» (CC0), con 84 animaciones embebidas. */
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
 * Espiga SceneView (Filament): personaje glTF animado dentro de Compose.
 * - `animationName`: animación glTF a reproducir en bucle («Idle», «Cheer», «Hit_A», …).
 * - Superficie con transparencia (`TextureSurface` + `isOpaque = false`) para
 *   componerlo sobre el fondo de la pantalla (el cielo del juego).
 * - Mientras el modelo carga (o si falla), se dibuja el muñeco pixel actual
 *   como marcador de posición: la pantalla nunca queda vacía.
 */
@Composable
fun Scene3DCharacter(
    animationName: String,
    modifier: Modifier = Modifier,
) {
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
                    lives = 5,
                    celebrateKey = 0,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Cargando personaje 3D…",
                    color = Color(0xFF9FB0C0),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 10.dp),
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
                    animationLoop = true,
                    scaleToUnits = 1.35f,
                    centerOrigin = Position(0f, -0.5f, 0f),
                    apply = { hideSimpleCharacterNodes() },
                )
            }
        }
    }
}
