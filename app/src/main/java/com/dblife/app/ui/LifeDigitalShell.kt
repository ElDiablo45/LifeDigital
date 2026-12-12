package com.dblife.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.dblife.app.ui.screens.CalendarScreen
import com.dblife.app.ui.screens.ConfigScreen
import com.dblife.app.ui.screens.HomeScreen
import com.dblife.app.ui.screens.MarketScreen
import com.dblife.app.ui.screens.StatsScreen
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelCardElevation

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
    // conserva el destino elegido al volver. Calendario y Estadísticas
    // (Fase 5) siguen el mismo patrón: se abren desde Inicio, ocultan la
    // barra inferior y vuelven con «Volver» o con el Atrás del sistema.
    var showConfig by rememberSaveable { mutableStateOf(false) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var showStatistics by rememberSaveable { mutableStateOf(false) }
    val showOverlay = showConfig || showCalendar || showStatistics

    // El botón Atrás del sistema sale de estas pantallas a Inicio, no de la app.
    BackHandler(enabled = showOverlay) {
        when {
            showConfig -> showConfig = false
            showCalendar -> showCalendar = false
            showStatistics -> showStatistics = false
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = pixelScreenColor(),
        bottomBar = {
            if (!showOverlay) {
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
            if (showConfig) {
                ConfigScreen(
                    repository = repository,
                    onBack = { showConfig = false },
                )
            } else if (showCalendar) {
                CalendarScreen(
                    repository = repository,
                    onBack = { showCalendar = false },
                )
            } else if (showStatistics) {
                StatsScreen(
                    repository = repository,
                    onBack = { showStatistics = false },
                )
            } else {
                when (destination) {
                    BottomDestination.HOME -> HomeScreen(
                        repository = repository,
                        onOpenConfig = { showConfig = true },
                        onOpenCalendar = { showCalendar = true },
                        onOpenStatistics = { showStatistics = true },
                    )
                    BottomDestination.MARKET -> MarketScreen(repository = repository)
                    BottomDestination.BLACK_MARKET -> BlackMarketScreen(repository = repository)
                }
            }
        }
    }
}

/**
 * Barra inferior flotante «Aldea viva» (Task 3): píldora de cristal despegada
 * del borde — margen lateral [PixelSpacing.ScreenMargin], 12 dp sobre el inset
 * de navegación del sistema (`navigationBarsPadding`), radio 24 dp, fondo
 * [PixelColors.GlassDark]/[PixelColors.GlassLight] según tema y borde 1 dp
 * `outline`. Al vivir en el `bottomBar` del [Scaffold], su alto total
 * (barra + respiro inferior + inset) ya entra en el padding del contenido:
 * nada queda oculto tras la píldora. Las alturas de [PixelSpacing] de los
 * items no cambian; destinos, textos y semántica M3 (rol Tab + `selected`,
 * icono y etiqueta siempre visibles) se conservan.
 */
@Composable
private fun PixelBottomBar(
    current: BottomDestination,
    onSelect: (BottomDestination) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = if (isSystemInDarkTheme()) PixelColors.GlassDark else PixelColors.GlassLight,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, scheme.outline),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = PixelSpacing.ScreenMargin,
                end = PixelSpacing.ScreenMargin,
                bottom = 12.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(PixelSpacing.BottomBarHeight),
        ) {
            BottomDestination.entries.forEach { dest ->
                val selected = dest == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Tab) { onSelect(dest) }
                        .semantics {
                            this.selected = selected
                            contentDescription = dest.label
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // Pastilla activa M3 `secondaryContainer` alrededor del icono
                    // suave: el contenedor mide lo mismo en los 3 items.
                    Box(
                        modifier = Modifier
                            .size(
                                width = PixelSpacing.BottomIconWidth,
                                height = PixelSpacing.BottomIconHeight,
                            )
                            .background(
                                color = if (selected) {
                                    scheme.secondaryContainer
                                } else {
                                    Color.Transparent
                                },
                                shape = RoundedCornerShape(percent = 50),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        // El icono se dibuja siempre con su paleta de reposo
                        // (tinta `onSurface` + dorado del tema): su paleta de
                        // seleccionado (blanco/dorado, pensada para la antigua
                        // pastilla `primary`) quedaría casi invisible sobre la
                        // `secondaryContainer` clara. La selección se lee en la
                        // pastilla, en la etiqueta `onSecondaryContainer` y en
                        // la semántica `selected`.
                        PixelBottomIcon(
                            destination = dest,
                            selected = false,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    // «Mercado negro» en dos líneas centradas para que no se
                    // trunque en pantallas estrechas (411 dp).
                    val labelText = if (dest == BottomDestination.BLACK_MARKET) {
                        "Mercado\nnegro"
                    } else {
                        dest.label
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    // Zona de etiqueta de DOS líneas CONSTANTE en los 3 items:
                    // la altura total del contenido (icono + hueco + zona) es
                    // idéntica siempre, sin saltos entre pestañas. El texto va
                    // pegado arriba de la zona, así «Inicio»/«Mercado» (1 línea)
                    // comparten la primera línea de base con «Mercado negro».
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.BottomLabelHeight)
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Text(
                            text = labelText,
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selected) scheme.onSecondaryContainer else pixelSecondaryText(),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}
