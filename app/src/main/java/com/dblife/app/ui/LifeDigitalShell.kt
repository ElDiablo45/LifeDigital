package com.dblife.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.LifeDigitalApp
import com.dblife.app.ui.components.BottomDestination
import com.dblife.app.ui.components.PixelBottomIcon
import androidx.compose.runtime.mutableStateOf
import com.dblife.app.ui.screens.BlackMarketScreen
import com.dblife.app.ui.screens.ConfigScreen
import com.dblife.app.ui.screens.HomeScreen
import com.dblife.app.ui.screens.MarketScreen
import com.dblife.app.ui.screens.Spike3DCharacterScreen
import com.dblife.app.ui.theme.PixelColors

/**
 * Shell principal: barra inferior pixel con 3 destinos en español
 * (Inicio, Mercado, Mercado negro) con iconos dibujados en Canvas.
 * Obtiene el repositorio del contenedor manual de `LifeDigitalApp`.
 */
@Composable
fun LifeDigitalShell(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember(context) {
        (context.applicationContext as LifeDigitalApp).container.repository
    }
    var destinationOrdinal by rememberSaveable { mutableIntStateOf(0) }
    val destination = BottomDestination.entries[destinationOrdinal.coerceIn(0, 2)]
    fun selectDestination(dest: BottomDestination) {
        destinationOrdinal = dest.ordinal
    }
    // Configuración no es una 4ª pestaña: se abre desde Inicio y la shell
    // conserva el destino elegido al volver.
    var showConfig by rememberSaveable { mutableStateOf(false) }

    // Espiga SceneView 3D: pantalla separada para evaluar el personaje vivo.
    var showSpike3D by rememberSaveable { mutableStateOf(false) }

    // El botón Atrás del sistema sale de Configuración/Espiga a Inicio, no de la app.
    BackHandler(enabled = showConfig || showSpike3D) {
        if (showSpike3D) showSpike3D = false else showConfig = false
    }

    Scaffold(
        modifier = modifier,
        containerColor = PixelColors.Parchment,
        bottomBar = {
            if (!showConfig && !showSpike3D) {
                PixelBottomBar(
                    current = destination,
                    onSelect = { selectDestination(it) },
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (showSpike3D) {
                Spike3DCharacterScreen(onBack = { showSpike3D = false })
            } else if (showConfig) {
                ConfigScreen(
                    repository = repository,
                    onBack = { showConfig = false },
                )
            } else {
                when (destination) {
                    BottomDestination.HOME -> HomeScreen(
                        repository = repository,
                        onOpenConfig = { showConfig = true },
                        onOpenSpike3D = { showSpike3D = true },
                    )
                    BottomDestination.MARKET -> MarketScreen(repository = repository)
                    BottomDestination.BLACK_MARKET -> BlackMarketScreen(repository = repository)
                }
            }
        }
    }
}

@Composable
private fun PixelBottomBar(
    current: BottomDestination,
    onSelect: (BottomDestination) -> Unit,
) {
    Surface(
        color = PixelColors.WoodDark,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp),
        ) {
            BottomDestination.entries.forEach { dest ->
                val selected = dest == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (selected) PixelColors.WoodMid else PixelColors.WoodDark)
                        .clickable(role = Role.Tab) { onSelect(dest) }
                        .semantics {
                            this.selected = selected
                            contentDescription = dest.label
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top,
                ) {
                    // Indicador superior pixel.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(
                                if (selected) {
                                    PixelColors.GoldAction
                                } else {
                                    PixelColors.WoodDark
                                },
                            ),
                    )
                    PixelBottomIcon(
                        destination = dest,
                        selected = selected,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(30.dp),
                    )
                    // «Mercado negro» en dos líneas centradas para que no se
                    // trunque a «MERCADO» en pantallas estrechas (411 dp).
                    val labelText = if (dest == BottomDestination.BLACK_MARKET) {
                        "Mercado\nnegro"
                    } else {
                        dest.label
                    }
                    Text(
                        text = labelText,
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) PixelColors.Cream else PixelColors.WoodPale,
                        textAlign = TextAlign.Center,
                        maxLines = if (dest == BottomDestination.BLACK_MARKET) 2 else 1,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}
