package com.dblife.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.ui.components.Scene3DCharacter

/** Animaciones (glTF) que la espiga ofrece para probar el mapeo evento → gesto. */
private val SpikeAnimations = listOf(
    "Idle" to "Reposo",
    "Cheer" to "Celebrar",
    "Hit_A" to "Daño",
    "Death_A" to "Caer",
    "Lie_Idle" to "Tumbado",
    "Interact" to "Saludar",
    "Jump_Idle" to "Saltar",
    "PickUp" to "Recoger",
)

/**
 * Pantalla de la espiga SceneView 3D (Fase «personaje vivo», investigación):
 * muestra el modelo KayKit «Rogue» (CC0) con sus animaciones reales y botones
 * para cambiar de gesto. No es diseño final: sirve para evaluar en el emulador
 * si este camino merece sustituir al muñeco pixel/vectorial.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Spike3DCharacterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var animationName by rememberSaveable { mutableStateOf("Idle") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF10161C))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF232B36),
                    contentColor = Color(0xFFE8EEF4),
                ),
            ) { Text(text = "Volver", fontSize = 14.sp) }
            Text(
                text = "Personaje 3D (prueba)",
                color = Color.White,
                fontSize = 19.sp,
                modifier = Modifier.padding(start = 14.dp),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF3A3423),
                            Color(0xFF1A212B),
                            Color(0xFF10161C),
                        ),
                    ),
                ),
        ) {
            Scene3DCharacter(
                animationName = animationName,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Text(
            text = "Modelo: KayKit Adventurers «Rogue» (CC0), renderizado con Filament/SceneView en Compose. Abajo, cada gesto del modelo:",
            color = Color(0xFF9FB0C0),
            fontSize = 14.sp,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SpikeAnimations.forEach { (name, label) ->
                val selected = animationName == name
                Button(
                    onClick = { animationName = name },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) Color(0xFFFFD23F) else Color(0xFF232B36),
                        contentColor = if (selected) Color(0xFF3A2500) else Color(0xFFE8EEF4),
                    ),
                ) {
                    Text(text = label, fontSize = 14.sp)
                }
            }
        }

        Text(
            text = "Animación actual: $animationName",
            color = Color(0xFFFFD23F),
            fontSize = 14.sp,
        )
    }
}
