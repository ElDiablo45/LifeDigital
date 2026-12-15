package com.dblife.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.core.content.pm.PackageInfoCompat
import com.dblife.app.LifeDigitalApp
import com.dblife.app.ui.components.BottomDestination
import com.dblife.app.ui.components.PixelBottomIcon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.ui.screens.BlackMarketScreen
import com.dblife.app.ui.screens.CalendarScreen
import com.dblife.app.ui.screens.ConfigScreen
import com.dblife.app.ui.screens.HomeScreen
import com.dblife.app.ui.screens.InventoryScreen
import com.dblife.app.ui.screens.MarketScreen
import com.dblife.app.ui.screens.OnboardingScreen
import com.dblife.app.ui.screens.ProfileScreen
import com.dblife.app.ui.screens.StatsScreen
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.UpdateDialog
import com.dblife.app.system.update.UpdateChecker
import com.dblife.app.system.update.UpdateInfo
import com.dblife.app.system.update.shouldCheckNow
import com.dblife.app.system.update.shouldShowUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Bypass de la puerta de configuración inicial SOLO para los humos
 * Robolectric heredados (Fases 1-5), con el mismo patrón que
 * `LocalPixelBreathing`: esos humos abren una BD fresca y ejercitan las
 * pantallas creando misiones/castigos/caprichos en modo inicial libre;
 * sembrar `completeInitialSetup()` en sus setups les rompería los flujos
 * de creación (tras el setup, fuera del día de edición el repo lanza y
 * ese día programa para el siguiente, ver `schedulingFor`). La app
 * real nunca lo provee: por defecto la puerta manda. El humo nuevo de
 * onboarding no lo usa.
 */
internal val LocalOnboardingBypass = staticCompositionLocalOf { false }

/**
 * Shell principal: barra inferior pegada con icono Lucide + etiqueta visible
 * y 5 destinos en español (Inicio, Mercado, Contrabando, Inventario, Perfil). La
 * etiqueta visible es también el `contentDescription` exacto de cada destino
 * y el estado seleccionado vive en la semántica (rol Tab + `selected`,
 * activo en blanco con punto azul bajo la etiqueta).
 * Obtiene el repositorio del contenedor manual de `LifeDigitalApp`.
 */
@Composable
fun LifeDigitalShell(
    modifier: Modifier = Modifier,
    updateChecker: UpdateChecker = UpdateChecker(),
) {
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
    // Configuración no es una pestaña: se abre desde Perfil (los accesos a
    // Configuración, Calendario y Estadísticas viven solo ahí) y la shell
    // conserva el destino elegido al volver. Calendario y Estadísticas
    // (Fase 5) siguen el mismo patrón desde Perfil: ocultan la barra
    // inferior y vuelven con «Volver» o con el Atrás del sistema.
    var showConfig by rememberSaveable { mutableStateOf(false) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var showStatistics by rememberSaveable { mutableStateOf(false) }
    val showOverlay = showConfig || showCalendar || showStatistics

    // Puerta de primera ejecución: sin setup se muestra el asistente a
    // pantalla completa (sin barra inferior); al terminar se entra al shell
    // normal. Mientras el flow aún no ha emitido (null) no se pinta ni el
    // asistente ni Inicio, para que una partida ya configurada no vea un
    // destello del asistente en el arranque. `onboardingDone` cierra la
    // puerta en cuanto el asistente termina, sin esperar a la emisión.
    val playerState by repository.player.collectAsStateWithLifecycle(initialValue = null)
    // Chequeo de actualización (sistema de versiones): versión instalada
    // leída del PackageManager (BuildConfig no se genera en este proyecto:
    // AGP 8.13 sin `buildFeatures.buildConfig`) y estado del diálogo. El
    // checker es parametrizable con el real por defecto para que los humos
    // puedan inyectar un manifiesto falso sin red.
    val installedVersionCode = remember(context) { installedVersionCodeOf(context) }
    var updateInfoToShow by remember { mutableStateOf<UpdateInfo?>(null) }
    val shellScope = rememberCoroutineScope()
    val onboardingBypass = LocalOnboardingBypass.current
    var onboardingDone by rememberSaveable { mutableStateOf(false) }
    val showOnboarding = !onboardingBypass && !onboardingDone &&
        playerState != null && playerState?.setupCompleted == false
    if (showOnboarding) {
        OnboardingScreen(
            repository = repository,
            onFinished = {
                onboardingDone = true
                destinationOrdinal = 0
                showConfig = false
                showCalendar = false
                showStatistics = false
            },
            modifier = modifier,
        )
        return
    }
    if (playerState == null && !onboardingBypass) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(pixelScreenColor()),
        )
        return
    }

    // Chequeo de actualización al abrir: una sola vez por sesión (clave =
    // `setupCompleted`, que solo pasa a true una vez) y SOLO con el setup
    // terminado —este efecto vive tras la puerta, nunca sobre el
    // asistente—. El instante `nowMs` se toma aquí, en la capa UI de
    // presentación, para el throttle de 24h; el dominio no se toca. Si
    // toca, se baja el manifiesto, se persiste SIEMPRE el instante del
    // intento (haya info o fallo) y solo se muestra si hay versión nueva
    // no descartada. Cualquier fallo deja la app igual, sin diálogo.
    LaunchedEffect(playerState?.setupCompleted) {
        if (playerState?.setupCompleted != true) return@LaunchedEffect
        try {
            val lastCheck = repository.lastUpdateCheckEpochMs.first()
            val nowMs = System.currentTimeMillis()
            if (!shouldCheckNow(lastCheck, nowMs)) return@LaunchedEffect
            val dismissed = repository.dismissedUpdateVersionCode.first()
            val info = try {
                updateChecker.fetchLatest()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            try {
                repository.setLastUpdateCheckEpochMs(nowMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sin persistencia, el diálogo puede mostrarse igual; el
                // siguiente arranque reintentará el chequeo.
            }
            if (shouldShowUpdate(installedVersionCode, dismissed, info)) {
                updateInfoToShow = info
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silencio total ante cualquier fallo de lectura/chequeo.
        }
    }

    // El botón Atrás del sistema sale de estas pantallas al destino que las
    // abrió (Perfil), no de la app.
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
                    updateChecker = updateChecker,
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
                    )
                    BottomDestination.MARKET -> MarketScreen(repository = repository)
                    BottomDestination.BLACK_MARKET -> BlackMarketScreen(repository = repository)
                    BottomDestination.INVENTORY -> InventoryScreen(repository = repository)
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

    // Popup de actualización (centrado, sobre el shell normal): «Más
    // tarde» persiste el descartado y cierra; «Actualizar» abre la URL
    // de descarga en el navegador y cierra. Sin navegador no se rompe la
    // sesión: se captura la excepción y la app sigue igual.
    updateInfoToShow?.let { info ->
        UpdateDialog(
            info = info,
            onLater = {
                updateInfoToShow = null
                shellScope.launch {
                    try {
                        repository.setDismissedUpdateVersionCode(info.latestVersionCode)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // El diálogo ya está cerrado; si el guardado falla,
                        // la versión podrá avisarse en un chequeo próximo.
                    }
                }
            },
            onUpdate = {
                updateInfoToShow = null
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)),
                    )
                } catch (e: ActivityNotFoundException) {
                    // Sin navegador que abra el enlace: no pasa nada.
                } catch (e: Exception) {
                    // Mismo trato: nunca romper la sesión por el enlace.
                }
            },
        )
    }
}

/** Código de versión instalado vía PackageManager (0 si no se puede leer). */
private fun installedVersionCodeOf(context: Context): Int = try {
    PackageInfoCompat.getLongVersionCode(
        context.packageManager.getPackageInfo(context.packageName, 0),
    ).toInt()
} catch (e: Exception) {
    0
}

/**
 * Barra inferior pegada profesional (spec UI profesional §3): franja a todo
 * ancho sobre el inset de navegación, fondo [PixelColors.BarBackground]
 * (#0E0E10) con borde superior fino `Border` de 1 dp. Cinco destinos con
 * icono Lucide de línea + etiqueta visible de 11 sp («Inicio», «Mercado»,
 * «Contrabando», «Inventario», «Perfil»): el activo va en blanco con un punto azul bajo la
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
