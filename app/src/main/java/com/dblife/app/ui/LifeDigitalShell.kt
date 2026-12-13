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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dblife.app.LifeDigitalApp
import com.dblife.app.ui.components.BottomDestination
import com.dblife.app.ui.components.PixelBottomIcon
import androidx.compose.runtime.mutableStateOf
import com.dblife.app.ui.screens.BlackMarketScreen
import com.dblife.app.ui.screens.CalendarScreen
import com.dblife.app.ui.screens.ConfigScreen
import com.dblife.app.ui.screens.HomeScreen
import com.dblife.app.ui.screens.MarketScreen
import com.dblife.app.ui.screens.ProfileScreen
import com.dblife.app.ui.screens.StatsScreen
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelCardElevation

/**
 * Shell principal: barra inferior flotante solo iconos con 4 destinos en
 * español (Inicio, Mercado, Mercado negro, Perfil) usando los Material
 * Symbols de librería (`ic_nav_home`, `ic_nav_store`, `ic_nav_moon`,
 * `ic_nav_person` vía [PixelBottomIcon]). Sin texto visible de destino: el
 * nombre de cada destino vive en su `contentDescription` exacto y el
 * estado seleccionado en la semántica (rol Tab + `selected`, pastilla
 * activa `secondaryContainer`).
 * Obtiene el repositorio del contenedor manual de `LifeDigitalApp`.
 */
@Composable
fun LifeDigitalShell(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember(context) {
        (context.applicationContext as LifeDigitalApp).container.repository
    }
    var destinationOrdinal by rememberSaveable { mutableIntStateOf(0) }
    val destination = BottomDestination.entries[
        destinationOrdinal.coerceIn(0, BottomDestination.entries.lastIndex)
    ]
    fun selectDestination(dest: BottomDestination) {
        destinationOrdinal = dest.ordinal
    }
    // Configuración no es una pestaña: se abre desde Inicio (y desde Perfil)
    // y la shell conserva el destino elegido al volver. Calendario y
    // Estadísticas (Fase 5) siguen el mismo patrón: se abren desde Inicio o
    // desde Perfil, ocultan la barra inferior y vuelven con «Volver» o con
    // el Atrás del sistema.
    var showConfig by rememberSaveable { mutableStateOf(false) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var showStatistics by rememberSaveable { mutableStateOf(false) }
    val showOverlay = showConfig || showCalendar || showStatistics

    // El botón Atrás del sistema sale de estas pantallas al destino que las
    // abrió (Inicio o Perfil), no de la app.
    BackHandler(enabled = showOverlay) {
        when {
            showConfig -> showConfig = false
            showCalendar -> showCalendar = false
            showStatistics -> showStatistics = false
        }
    }
    // Perfil es un destino de la barra: su Atrás vuelve a Inicio (los
    // overlays abiertos desde Perfil conservan su propio Atrás arriba).
    BackHandler(
        enabled = !showOverlay && destination == BottomDestination.PROFILE,
    ) {
        selectDestination(BottomDestination.HOME)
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
                    BottomDestination.PROFILE -> ProfileScreen(
                        repository = repository,
                        onOpenStats = { showStatistics = true },
                        onOpenCalendar = { showCalendar = true },
                        onOpenConfig = { showConfig = true },
                    )
                }
            }
        }
    }
}

/**
 * Barra inferior flotante solo iconos («Aldea viva» + actualización §8):
 * píldora de cristal despegada del borde — margen lateral
 * [PixelSpacing.ScreenMargin], 12 dp sobre el inset de navegación del
 * sistema (`navigationBarsPadding`), radio 24 dp, fondo
 * [PixelColors.GlassDark]/[PixelColors.GlassLight] según tema y borde 1 dp
 * `outline`. Al vivir en el `bottomBar` del [Scaffold], su alto total
 * (barra + respiro inferior + inset) ya entra en el padding del contenido:
 * nada queda oculto tras la píldora. Sin texto visible de destino: icono de
 * librería de 26 dp sobre la pastilla activa `secondaryContainer` (58×36 dp,
 * la misma en los 4 items), target clicable a todo alto (64 dp ≥ 48 dp) y
 * semántica M3 por destino (rol Tab + `selected` + `contentDescription`
 * exacto). Cada item pesa igual (`weight(1f)`): a 411 dp cada target mide
 * ~94 dp y a 320 dp ~72 dp, sin salirse nunca de la píldora.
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
                    // Pastilla activa M3 `secondaryContainer` alrededor del
                    // icono: el contenedor mide lo mismo en los 4 items y el
                    // icono se tiñe con el par `onSecondaryContainer` /
                    // `onSurfaceVariant` dentro de [PixelBottomIcon].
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
                        PixelBottomIcon(
                            destination = dest,
                            selected = selected,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }
    }
}
