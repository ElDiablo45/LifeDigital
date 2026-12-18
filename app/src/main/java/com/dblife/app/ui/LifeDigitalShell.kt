package com.dblife.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.PunishmentStatus
import com.dblife.app.ui.components.BottomDestination
import com.dblife.app.ui.components.PixelActionButton
import com.dblife.app.ui.components.ObsidianCard
import com.dblife.app.ui.components.PixelBottomIcon
import com.dblife.app.ui.components.PixelLockIcon
import com.dblife.app.ui.components.PixelTonalButton
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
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
import com.dblife.app.ui.theme.LocalPixelBreathing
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
 * y 5 destinos en español. El orden VISUAL de la barra es Contrabando ·
 * Mercado · Inicio · Inventario · Perfil ([BottomDestination.orderedForBar]);
 * el enum conserva su orden interno porque el shell persiste su ordinal en
 * saved-state. La etiqueta visible es también el `contentDescription` exacto
 * de cada destino y el estado seleccionado vive en la semántica (rol Tab +
 * `selected`, activo en blanco con punto azul bajo la etiqueta).
 * Obtiene el repositorio del contenedor manual de `LifeDigitalApp`.
 *
 * Bloqueo por castigo pendiente: mientras exista al menos un castigo
 * PENDING, Mercado/Contrabando/Perfil llevan candado y muestran la pantalla
 * de bloqueo, Inicio bloquea las acciones de misión y un bloom rojo cubre la
 * pantalla; Inicio e Inventario quedan siempre operativos. Todo reactivo
 * desde el Flow de castigos, sin refrescos manuales.
 */
@Composable
fun LifeDigitalShell(
    modifier: Modifier = Modifier,
    updateChecker: UpdateChecker = UpdateChecker(),
    // Solo para humos con reloj falso: siembran un castigo pendiente de
    // verdad (liquidación tras avanzar el día) en una BD en memoria, algo
    // imposible con el reloj del sistema del contenedor. La app real nunca
    // lo pasa (null → el repositorio del contenedor, como siempre).
    repositoryOverride: GameRepository? = null,
) {
    val context = LocalContext.current
    val repository = remember(context, repositoryOverride) {
        repositoryOverride
            ?: (context.applicationContext as LifeDigitalApp).container.repository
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
    // Sección inicial de Configuración al abrirla desde el CTA del estado
    // vacío del Mercado («objetos-header»); se resetea al volver.
    var configInitialSectionKey by rememberSaveable { mutableStateOf<String?>(null) }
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
    // Castigos pendientes para el bloqueo: el Flow ya emite solo los PENDING
    // (contrato del repositorio); el `any` sobre el estado lo deja explícito
    // y reactivo (completar, anular o expirar desbloquea al instante).
    val pendingPunishments by repository.punishments.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val punishmentBlocked = pendingPunishments.any { it.status == PunishmentStatus.PENDING }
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
            showConfig -> {
                showConfig = false
                configInitialSectionKey = null
            }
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

    // Al aparecer un castigo pendiente se cierran los overlays de Perfil
    // (Configuración/Calendario/Estadísticas) para que no queden abiertos
    // tras el candado: la pestaña muestra su pantalla de bloqueo.
    LaunchedEffect(punishmentBlocked) {
        if (punishmentBlocked) {
            showConfig = false
            showCalendar = false
            showStatistics = false
        }
    }
    val overlayVisible = showOverlay && !punishmentBlocked

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pixelScreenColor(),
        bottomBar = {
            if (!overlayVisible) {
                PixelBottomBar(
                    current = destination,
                    blocked = punishmentBlocked,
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
            if (punishmentBlocked &&
                destination in BottomDestination.lockedWhilePunishmentPending
            ) {
                // Pantalla de bloqueo: sustituye al contenido real de
                // Mercado/Contrabando/Perfil mientras haya castigo pendiente
                // (también si el castigo aparece estando ya dentro).
                PunishmentLockScreen(
                    onViewPunishment = { selectDestination(BottomDestination.HOME) },
                    onOpenInventory = { selectDestination(BottomDestination.INVENTORY) },
                )
            } else if (showConfig) {
                ConfigScreen(
                    repository = repository,
                    onBack = {
                        showConfig = false
                        configInitialSectionKey = null
                    },
                    updateChecker = updateChecker,
                    initialSectionKey = configInitialSectionKey,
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
                Crossfade(
                    targetState = destination,
                    animationSpec = if (LocalPixelBreathing.current) {
                        tween(durationMillis = 180)
                    } else {
                        snap()
                    },
                    label = "shellDestination",
                ) { dest ->
                    when (dest) {
                        BottomDestination.HOME -> HomeScreen(
                            repository = repository,
                        )
                        BottomDestination.MARKET -> MarketScreen(
                            repository = repository,
                            onOpenShopConfig = {
                                configInitialSectionKey = "objetos-header"
                                showConfig = true
                            },
                        )
                        BottomDestination.BLACK_MARKET -> BlackMarketScreen(
                            repository = repository,
                        )
                        BottomDestination.INVENTORY -> InventoryScreen(
                            repository = repository,
                            onOpenMarket = {
                                selectDestination(BottomDestination.MARKET)
                            },
                        )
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
    // Bloom rojo de castigo pendiente: sobre todo el shell (sin interceptar
    // toques), estático y determinista. Los diálogos de Compose van en otra
    // ventana y no se tiñen.
    if (punishmentBlocked) {
        PunishmentBloom(modifier = Modifier.fillMaxSize())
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
 * icono Lucide de línea + etiqueta visible de 11 sp, en orden visual
 * Contrabando · Mercado · Inicio · Inventario · Perfil
 * ([BottomDestination.orderedForBar]): el activo va en blanco con un punto
 * azul bajo la etiqueta y el resto en gris secundario. Cada item pesa igual
 * (`weight(1f)`) y el target clicable ocupa toda la altura (64 dp ≥ 48 dp);
 * la semántica es M3 por destino (rol Tab + `selected` +
 * `contentDescription` exacto, que coincide con la etiqueta visible). Sin
 * píldora flotante ni cristal. Con [blocked] (castigo pendiente), Mercado,
 * Contrabando y Perfil enseñan un candado rojo en vez de su icono (el item
 * sigue siendo tocable: abre la pantalla de bloqueo); Inicio e Inventario
 * nunca llevan candado.
 */
@Composable
private fun PixelBottomBar(
    current: BottomDestination,
    blocked: Boolean,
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
                BottomDestination.orderedForBar.forEach { dest ->
                    val selected = dest == current
                    val locked = blocked &&
                        dest in BottomDestination.lockedWhilePunishmentPending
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
                            .padding(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        // Halo translúcido tras el icono activo (el punto azul
                        // bajo la etiqueta se conserva tal cual).
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    color = if (selected) {
                                        PixelColors.Accent.copy(alpha = 0.14f)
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
                                modifier = Modifier.size(24.dp),
                                locked = locked,
                            )
                        }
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

/**
 * Pantalla de bloqueo por castigo pendiente: sustituye al contenido real de
 * Mercado, Contrabando y Perfil mientras haya castigo. Candado grande,
 * título y texto fijos, y «Ver castigo» lleva a Inicio (donde se cumple el
 * castigo). El Inventario no pasa por aquí nunca.
 */
@Composable
private fun PunishmentLockScreen(
    onViewPunishment: () -> Unit,
    onOpenInventory: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pixelScreenColor())
            .padding(
                horizontal = PixelSpacing.ScreenMargin,
                vertical = PixelSpacing.StepLarge,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Centro elevado en tarjeta obsidiana: el bloque completo (candado,
        // título, texto y botones) va dentro con huecos fijos.
        ObsidianCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PixelSpacing.StepLarge,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepLarge),
            ) {
                // Halo carmesí sutil tras el candado.
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        PixelColors.Danger.copy(alpha = 0.22f),
                                        Color.Transparent,
                                    ),
                                ),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    PixelLockIcon(modifier = Modifier.size(72.dp))
                }
            Text(
                text = "Castigo pendiente",
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Completa el castigo pendiente para desbloquear esto. " +
                    "El Inventario sigue disponible por si tienes un objeto " +
                    "para anularlo o protegerte.",
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = pixelSecondaryText(),
                textAlign = TextAlign.Center,
            )
            PixelActionButton(
                text = "Ver castigo",
                onClick = onViewPunishment,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PixelSpacing.ButtonHeight),
            )
            PixelTonalButton(
                text = "Ir al Inventario",
                onClick = onOpenInventory,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PixelSpacing.ButtonHeight),
            )
            }
        }
    }
}

/**
 * Bloom rojo de castigo pendiente: viñeta radial estática sobre todo el
 * shell con `drawBehind` (sin capas de imagen ni animación: determinista en
 * tests y capturas, y sin interceptar toques porque no hay `clickable` ni
 * `pointerInput`). Valores: centro transparente hasta el 45 % del radio
 * (radio = 0,72 × dimensión mayor, así el centro queda limpio y el texto no
 * se lava), rojo de error `Danger` (#F2555A) al 20 % en el 75 % y al 42 % en
 * el borde; encima, un resplandor perimetral suave (trazo de 10 dp al 16 %)
 * y el borde exterior fino (3 dp al 55 %). Los diálogos de Compose viven en
 * otra ventana: este overlay nunca los pinta.
 */
@Composable
private fun PunishmentBloom(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val danger = PixelColors.Danger
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.45f to Color.Transparent,
                            0.62f to danger.copy(alpha = 0.08f),
                            0.75f to danger.copy(alpha = 0.20f),
                            1f to danger.copy(alpha = 0.42f),
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = maxOf(size.width, size.height) * 0.72f,
                    ),
                )
                val glowWidth = 12.dp.toPx()
                val glowCorner = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                drawRoundRect(
                    color = danger.copy(alpha = 0.16f),
                    topLeft = Offset(glowWidth / 2f, glowWidth / 2f),
                    size = Size(size.width - glowWidth, size.height - glowWidth),
                    cornerRadius = glowCorner,
                    style = Stroke(width = glowWidth),
                )
                val edgeWidth = 3.dp.toPx()
                drawRoundRect(
                    color = danger.copy(alpha = 0.55f),
                    topLeft = Offset(edgeWidth / 2f, edgeWidth / 2f),
                    size = Size(size.width - edgeWidth, size.height - edgeWidth),
                    cornerRadius = glowCorner,
                    style = Stroke(width = edgeWidth),
                )
            },
    )
}
