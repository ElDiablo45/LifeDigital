package com.dblife.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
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

/**
 * Shell principal: barra inferior pegada con icono Lucide + etiqueta visible
 * y 4 destinos en español (Inicio, Mercado, Contrabando, Perfil). La
 * etiqueta visible es también el `contentDescription` exacto de cada destino
 * y el estado seleccionado vive en la semántica (rol Tab + `selected`,
 * activo en blanco con punto azul bajo la etiqueta).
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
 * Barra inferior pegada profesional (spec UI profesional §3): franja a todo
 * ancho sobre el inset de navegación, fondo [PixelColors.BarBackground]
 * (#0E0E10) con borde superior fino `Border` de 1 dp. Cuatro destinos con
 * icono Lucide de línea + etiqueta visible de 11 sp («Inicio», «Mercado»,
 * «Contrabando», «Perfil»): el activo va en blanco con un punto azul bajo la
 * etiqueta y el resto en gris secundario. Cada item pesa igual (`weight(1f)`)
 * y el target clicable ocupa toda la altura (64 dp ≥ 48 dp); la semántica es
 * M3 por destino (rol Tab + `selected` + `contentDescription` exacto, que
 * coincide con la etiqueta visible). Sin píldora flotante ni cristal.
 */
@Composable
private fun PixelBottomBar(
    current: BottomDestination,
    onSelect: (BottomDestination) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Borde superior fino de la franja.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(PixelColors.Border),
        )
        Surface(color = PixelColors.BarBackground) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(PixelSpacing.BottomBarHeight),
            ) {
                BottomDestination.entries.forEach { dest ->
                    val selected = dest == current
                    val labelColor = if (selected) {
                        PixelColors.TextPrimary
                    } else {
                        PixelColors.TextSecondary
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(role = Role.Tab) { onSelect(dest) }
                            .semantics {
                                this.selected = selected
                                contentDescription = dest.label
                            }
                            .padding(top = 6.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        PixelBottomIcon(
                            destination = dest,
                            selected = selected,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = dest.label,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = labelColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // Punto indicador bajo la etiqueta: azul en el destino
                        // activo y transparente (misma altura) en el resto,
                        // para que icono y texto no salten entre pestañas.
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(4.dp)
                                .background(
                                    color = if (selected) {
                                        PixelColors.AccentText
                                    } else {
                                        Color.Transparent
                                    },
                                    shape = RoundedCornerShape(percent = 50),
                                ),
                        )
                    }
                }
            }
        }
    }
}
