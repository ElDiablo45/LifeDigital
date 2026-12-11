package com.dblife.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import io.github.sceneview.node.ModelNode as SceneModelNode
import io.github.sceneview.node.Node
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader

/** Modelo del personaje principal 3D: KayKit Adventurers «Rogue» (CC0), con 84 animaciones embebidas. */
const val KAYKIT_ROGUE_MODEL = "models/Rogue.glb"

/**
 * Fragmentos de nombre (en minúsculas) que marcan un nodo de arma en los
 * glTF de KayKit (Rogue/Knight/Barbarian/Mage): cualquier nodo cuyo nombre
 * contenga uno de estos fragmentos se oculta para un personaje sencillo.
 * El casco, los sombreros y las capas NO se ocultan: forman parte del
 * atuendo equipado.
 */
private val HiddenModelNodeSubstrings = listOf(
    "knife",
    "crossbow",
    "throwable",
    "sword",
    "axe",
    "shield",
    "staff",
    "wand",
    "spellbook",
    "mug",
)

/** Oculta recursivamente los nodos de armas indicados por nombre glTF. */
private fun Node.hideSimpleCharacterNodes() {
    val nodeName = name?.lowercase()
    if (nodeName != null && HiddenModelNodeSubstrings.any { nodeName.contains(it) }) {
        isVisible = false
    }
    childNodes.forEach { it.hideSimpleCharacterNodes() }
}

/**
 * Personaje principal 3D (SceneView/Filament): personaje glTF animado dentro
 * de Compose, montado en Inicio sobre el fondo de pueblo/granja.
 *
 * - `modelAsset`: modelo glTF a cargar (atuendo equipado de la Fase 5:
 *   «models/Rogue.glb» por defecto, o Knight/Barbarian/Mage). En SceneView
 *   4.18.0 la instancia/modelo anterior no se libera al cambiar de asset:
 *   queda retenido en el `ModelLoader` hasta su dispose; en la navegación
 *   actual `HomeScene` se desmonta al salir de Inicio, así que el impacto
 *   práctico es nulo.
 * - `animationName`/`animationLoop`: animación glTF a reproducir («Idle»,
 *   «Jump_Idle», «Hit_A», «Death_A», «Lie_Idle», …) y si va en bucle. El
 *   nodo NO se remonta al cambiar de animación: remontarlo con
 *   `key(modelAsset, animationName)` destruye el nodo viejo y, con él, las
 *   entidades compartidas de la misma `ModelInstance`; verificado en
 *   emulador, el personaje desaparecía al volver a «Idle» tras un salto y
 *   el hueco quedaba vacío hasta cambiar de pestaña. En su lugar, control
 *   manual sobre el MISMO nodo: el `ModelNode` se crea con
 *   `autoAnimate = false` y `animationName = null`, y un
 *   `LaunchedEffect(instance, animationName, animationLoop)` reproduce el
 *   clip pedido en este orden —`playingAnimations.clear()`,
 *   `animator.resetBoneMatrices()` (limpia los transforms que el clip
 *   anterior escribió en los subnodos, p. ej. el frame final de un clip sin
 *   bucle), `playAnimation(animationName, loop = animationLoop)`— sin
 *   destruir ni recrear el nodo.
 * - `fallbackLives`/`fallbackCelebrateKey`: estado que recibe el muñeco
 *   pixel de reserva (carga del modelo o 3D desactivado).
 * - Superficie con transparencia (`TextureSurface` + `isOpaque = false`) para
 *   componerlo sobre el fondo de la pantalla (el cielo del juego).
 * - Si `LocalUse3DCharacter` es falso (tests Robolectric, donde Filament
 *   nativo no corre en JVM), se dibuja directamente el muñeco pixel SIN
 *   crear ningún Engine de Filament.
 * - Mientras el modelo carga (o si falla), se dibuja el muñeco pixel como
 *   marcador de posición: la pantalla nunca queda vacía.
 * - Encuadre fijo 100 % manual: cámara por defecto sin manipulador,
 *   `autoFitContent = false` y `autoCenterContent = false`. Este último
 *   desactiva el pase de auto-centrado de la librería, que traduce el
 *   contenido según los bounds animados en cada frame; nuestro encuadre
 *   es manual (`scaleToUnits` + `centerOrigin` del `ModelNode`), así que el
 *   pase sobra y puede desplazar al personaje según la pose. Con la escala
 *   1,35 usada en la prueba aislada el personaje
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
    modelAsset: String = KAYKIT_ROGUE_MODEL,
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
    val instance = rememberModelInstance(modelLoader, modelAsset)

    // Nodo capturado en el `apply` del ModelNode para controlar la animación
    // a mano sobre el mismo nodo, sin remontarlo al cambiar de clip (ver KDoc).
    val nodeHolder = remember { mutableStateOf<SceneModelNode?>(null) }

    LaunchedEffect(instance, animationName, animationLoop) {
        val node = nodeHolder.value ?: return@LaunchedEffect
        node.playingAnimations.clear()
        node.animator.resetBoneMatrices()
        node.playAnimation(animationName, loop = animationLoop)
    }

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
                autoCenterContent = false,
                autoFitContent = false,
                cameraManipulator = null,
            ) {
                // Un solo nodo por instance: la animación se controla a mano
                // en el LaunchedEffect de arriba, sin remontar (ver KDoc).
                ModelNode(
                    modelInstance = instance,
                    autoAnimate = false,
                    animationName = null,
                    scaleToUnits = 2.3f,
                    centerOrigin = Position(0f, -0.5f, 0f),
                    // Tumbado, el cuerpo se extiende en profundidad y asoma
                    // por debajo del escenario: se levanta dentro del encuadre.
                    position = if (animationName == "Lie_Idle" || animationName == "Death_A") {
                        Position(0f, 0.45f, 0f)
                    } else {
                        Position(0f, 0f, 0f)
                    },
                    apply = {
                        nodeHolder.value = this
                        hideSimpleCharacterNodes()
                    },
                )
            }
        }
    }
}
