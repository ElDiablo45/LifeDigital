package com.dblife.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.Mission
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.MissionProgress
import com.dblife.app.domain.PendingPunishment
import com.dblife.app.domain.Player
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.TimerSession
import com.dblife.app.domain.TimerStatus
import com.dblife.app.domain.VerifyType
import com.dblife.app.system.timer.TimerService
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.dblife.app.ui.components.PixelBackground
import com.dblife.app.ui.components.PixelScene
import com.dblife.app.ui.components.PixelCheckIcon
import com.dblife.app.ui.components.PixelCoin
import com.dblife.app.ui.components.PixelHearts
import com.dblife.app.ui.components.PixelHudCoinIcon
import com.dblife.app.ui.components.PixelStreakSegment
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.components.PixelProgressBar
import com.dblife.app.ui.theme.LocalPixelBreathing
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelBorderColor
import com.dblife.app.ui.components.pixelCardColor
import com.dblife.app.ui.components.pixelGreenActionColor
import com.dblife.app.ui.components.pixelOnGreenActionColor
import com.dblife.app.ui.components.pixelCardElevatedColor
import com.dblife.app.ui.components.pixelPrimaryColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelGoldText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.pixelGlassColor
import com.dblife.app.ui.components.PixelGlassButton
import com.dblife.app.ui.components.PixelPrimaryButton
import com.dblife.app.ui.components.PixelActionButton
import com.dblife.app.ui.components.PixelGoldButton
import com.dblife.app.ui.components.PixelTonalButton

/**
 * Alto de la lámina de Inicio como fracción del alto útil de la pantalla
 * (Task 4 de Aldea viva): el resto es la franja de escena PLAZA visible
 * sobre la lámina, con el HUD flotando encima. Ajustado contra las
 * capturas Robolectric de 411 dp: con lista de misiones suficiente para
 * leer el primer encargo entero sin dejar la escena reducida a una tira.
 */
private const val HomeSheetHeightFraction = 0.56f

/**
 * Pantalla de Inicio (Fase 1): escena de pueblo/granja con la cabecera HUD
 * (corazones, monedas, nivel y racha) y las misiones del periodo agrupadas
 * por frecuencia; las monedas siguen volando al contador al cobrar una
 * recompensa. Calendario y Estadísticas se abren desde aquí, junto a
 * Configuración.
 *
 * Composición «Aldea viva» (Task 4): la escena PLAZA ocupa TODA la pantalla
 * (detrás del HUD y de la lámina); el HUD flota en píldoras de cristal sobre
 * la franja superior de la escena y una lámina anclada al borde inferior
 * (radio superior 28 dp, cristal) sube sobre la escena con los accesos a
 * caballo de su borde superior, la cabecera «Tus misiones» y la lista
 * scrolleable existente. El [androidx.compose.material3.Scaffold] del shell
 * ya reserva la barra inferior flotante: la lámina llega hasta el alto útil
 * y el scroll interno conserva su `ScrollEndPadding` sin duplicar nada.
 */
@Composable
fun HomeScreen(
    repository: GameRepository,
    onOpenConfig: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenStatistics: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val player by repository.player.collectAsStateWithLifecycle(
        initialValue = Player(coins = 0, xp = 0, level = 1, lives = GameConfig.maxLives, streakDays = 0),
    )
    val missions by repository.missions.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val punishments by repository.punishments.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val punishmentDefs by repository.punishmentDefs.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val inventory by repository.inventory.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val resurrection by repository.resurrection.collectAsStateWithLifecycle(
        initialValue = ResurrectionMission(
            name = "Misión de resurrección",
            iconKey = "heart",
            targetQty = 1,
            verifyType = com.dblife.app.domain.VerifyType.MANUAL,
            currentQty = 0,
        ),
    )
    val timerSessions by repository.timerSessions.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val shieldQty = inventory.firstOrNull { it.itemKey == ShopCatalog.SHIELD }?.quantity ?: 0

    // Estado de Health Connect leído desde la UI (Fase 4): se refresca al
    // abrir Inicio y cada vez que vuelve de pedir el permiso. En
    // Robolectric la lectura degrada a «no disponible» sin crashear.
    val context = LocalContext.current
    var healthUiState by remember {
        mutableStateOf(HealthUiState(sdkAvailable = false, grantedKinds = emptySet()))
    }
    var healthRefreshKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(context, healthRefreshKey) {
        healthUiState = try {
            readHealthUiState(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HealthUiState(sdkAvailable = false, grantedKinds = emptySet())
        }
    }

    val scope = rememberCoroutineScope()
    var showNewMission by rememberSaveable { mutableStateOf(false) }
    // Entrada de la lámina (Aldea viva Task 4): subida suave ≤300 ms UNA sola
    // vez por sesión de Inicio. `sheetHasEntered` es saveable en el shell de
    // esta pantalla: sobrevive a recomposiciones y a salir/volver de la
    // pestaña sin repetir la subida. Con el movimiento reducido apagado
    // (`LocalPixelBreathing = false`, así van los tests) el estado inicial
    // ya es el final (1f) y no se anima nada.
    var sheetHasEntered by rememberSaveable { mutableStateOf(false) }
    val pixelBreathing = LocalPixelBreathing.current
    val sheetEntrance = remember {
        Animatable(if (sheetHasEntered || !pixelBreathing) 1f else 0f)
    }
    LaunchedEffect(Unit) {
        if (!sheetHasEntered && pixelBreathing) {
            sheetEntrance.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            )
        }
        sheetHasEntered = true
    }
    var pendingMissionId by remember { mutableStateOf<Long?>(null) }
    var pendingPunishmentId by remember { mutableStateOf<Long?>(null) }
    var pendingResurrection by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var celebrateKey by remember { mutableIntStateOf(0) }
    var rewardCoins by remember { mutableStateOf<Int?>(null) }
    var rewardKey by remember { mutableIntStateOf(0) }
    var busyTimerMissionId by remember { mutableStateOf<Long?>(null) }
    var busyHealth by remember { mutableStateOf(false) }

    // Al abrir Inicio se liquidan los periodos vencidos (idempotente en el
    // repositorio). Los errores se muestran tal cual, sin genérico.
    LaunchedEffect(Unit) {
        try {
            repository.settleElapsedPeriods()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = e.message?.takeIf { it.isNotBlank() }
                ?: "No se pudieron liquidar los periodos vencidos."
        }
    }

    fun addProgress(missionId: Long, delta: Int) {
        if (pendingMissionId != null || delta <= 0) return
        pendingMissionId = missionId
        scope.launch {
            try {
                val outcome = repository.addProgress(missionId, delta)
                errorMessage = null
                if (outcome.justCompleted || outcome.coinsAwarded > 0) {
                    // celebrateKey se conserva: marca el momento de cobro que
                    // dispara el vuelo de monedas hacia el contador del HUD.
                    celebrateKey++
                }
                if (outcome.coinsAwarded > 0) {
                    rewardCoins = outcome.coinsAwarded
                    rewardKey++
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo guardar el progreso. Inténtalo de nuevo."
            } finally {
                pendingMissionId = null
            }
        }
    }

    // Permiso de notificaciones (Android 13+) solo al pulsar «Iniciar
    // temporizador»: si falta se pide primero y, se conceda o se deniegue,
    // el temporizador arranca igual (sin avisar al terminar si se denegó).
    val ensureNotificationsPermission = rememberEnsureNotificationsPermission(
        onDenied = {
            infoMessage =
                "Sin permiso de notificaciones el temporizador seguirá " +
                    "funcionando pero no avisará al terminar"
        },
    )

    fun startTimerNow(mission: Mission) {
        if (busyTimerMissionId != null) return
        busyTimerMissionId = mission.id
        scope.launch {
            try {
                val session = repository.startTimer(mission.id)
                try {
                    TimerService.start(
                        context.applicationContext,
                        session.id,
                        mission.name,
                        session.endsAtEpochMs,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Sin servicio en primer plano la alarma de respaldo
                    // programada por el repositorio completa igual.
                }
                errorMessage = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo iniciar el temporizador. Inténtalo de nuevo."
            } finally {
                busyTimerMissionId = null
            }
        }
    }

    fun onStartTimerTapped(mission: Mission) {
        ensureNotificationsPermission { startTimerNow(mission) }
    }

    fun cancelTimer(session: TimerSession) {
        if (busyTimerMissionId != null) return
        busyTimerMissionId = session.missionId
        scope.launch {
            try {
                repository.cancelTimer(session.id)
                try {
                    TimerService.stopSession(context.applicationContext, session.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // La sesión ya está cancelada en el repositorio.
                }
                errorMessage = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo cancelar el temporizador. Inténtalo de nuevo."
            } finally {
                busyTimerMissionId = null
            }
        }
    }

    fun refreshHealthOnTap() {
        if (busyHealth) return
        busyHealth = true
        scope.launch {
            try {
                repository.refreshHealthProgress()
                healthRefreshKey++
                errorMessage = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo actualizar el progreso de salud. Inténtalo de nuevo."
            } finally {
                busyHealth = false
            }
        }
    }

    // «Conceder permiso» abre la pantalla del sistema de Health Connect
    // (contrato oficial 1.1.0); al volver se refrescan el estado leído
    // por la UI y el progreso ya fijado por el repositorio.
    val healthPermissionRequester = rememberHealthPermissionRequester(
        onResult = {
            busyHealth = false
            healthRefreshKey++
            scope.launch {
                try {
                    repository.refreshHealthProgress()
                    errorMessage = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errorMessage = e.message?.takeIf { it.isNotBlank() }
                        ?: "No se pudo actualizar el progreso de salud. Inténtalo de nuevo."
                }
            }
        },
    )

    fun requestHealthPermissionOnTap(kind: HealthKind) {
        if (busyHealth) return
        busyHealth = true
        healthPermissionRequester(setOf(kind))
    }

    fun completePunishment(punishmentId: Long) {
        if (pendingPunishmentId != null) return
        pendingPunishmentId = punishmentId
        scope.launch {
            try {
                val done = repository.completePunishment(punishmentId)
                errorMessage = null
                infoMessage = if (done) {
                    "Castigo cumplido."
                } else {
                    "Ese castigo ya no está pendiente."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo cumplir el castigo. Inténtalo de nuevo."
            } finally {
                pendingPunishmentId = null
            }
        }
    }

    fun annulPunishmentWithShield(punishmentId: Long) {
        if (pendingPunishmentId != null) return
        pendingPunishmentId = punishmentId
        scope.launch {
            try {
                val done = repository.useShieldOnPunishment(punishmentId)
                errorMessage = null
                infoMessage = if (done) {
                    "Castigo anulado con escudo."
                } else {
                    "No se pudo anular el castigo con escudo."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo anular el castigo con escudo."
            } finally {
                pendingPunishmentId = null
            }
        }
    }

    fun addResurrection(delta: Int) {
        if (pendingResurrection || delta <= 0) return
        pendingResurrection = true
        scope.launch {
            try {
                val outcome = repository.addResurrectionProgress(delta)
                errorMessage = null
                if (outcome.justCompleted) {
                    celebrateKey++
                    infoMessage = "¡Has resucitado con ${GameConfig.reviveLives} vidas!"
                } else {
                    infoMessage = "Progreso de resurrección actualizado: ${outcome.newQty}."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo actualizar la misión de resurrección."
            } finally {
                pendingResurrection = false
            }
        }
    }

    val sheetShiftPx = with(LocalDensity.current) { 40.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor())
            .clipToBounds(),
    ) {
        val sheetHeight = maxHeight * HomeSheetHeightFraction
        val sceneStripHeight = maxHeight - sheetHeight

        // 1) Escena PLAZA a sangre: fondo de toda la pantalla, detrás del
        // HUD (franja superior) y de la lámina (parte baja).
        PixelBackground(
            scene = PixelScene.PLAZA,
            modifier = Modifier.fillMaxSize(),
        )

        // 2) HUD flotante sobre la franja de escena (píldoras de cristal,
        // mismas semánticas y cotas anti-desborde B1; el vuelo de monedas
        // conserva su geometría dentro de esta franja).
        HomeScene(
            player = player,
            celebrateKey = celebrateKey,
            rewardCoins = rewardCoins,
            rewardKey = rewardKey,
            onRewardAnimationFinished = { rewardCoins = null },
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(sceneStripHeight),
        )

        // 3) Lámina anclada al borde inferior: radio solo arriba (28 dp),
        // esquinas inferiores rectas contra el borde útil (el Scaffold ya
        // reservó la barra flotante), fondo de cristal y borde fino
        // `outline`. La entrada única desplaza el conjunto (lámina +
        // accesos) con `graphicsLayer`; al subir, el borde inferior sale
        // del recorte inferior en vez de solapar la barra.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(sheetHeight)
                .graphicsLayer {
                    translationY = (1f - sheetEntrance.value) * sheetShiftPx
                    alpha = sheetEntrance.value
                },
        ) {
            // Fondo de cristal de la lámina como capa vacía dibujada
            // primero: la fila de accesos y la columna de contenido son
            // HERMANAS del Surface (no hijas), así el Surface no recorta
            // la mitad de los accesos que sobresale sobre el borde (su
            // contenido sí se recorta a la forma) y la columna
            // transparente no los tapa. El orden de composición fija el
            // orden de foco: accesos → cabecera → lista.
            Surface(
                color = pixelGlassColor(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                border = pixelSubtleBorder(),
                shadowElevation = pixelCardElevation(),
                modifier = Modifier.fillMaxSize(),
            ) {}
            // Accesos a caballo del borde superior (Configuración se
            // abre desde Inicio, sin 4ª pestaña, y está siempre
            // visible; Calendario y Estadísticas siguen el mismo
            // patrón desde la Fase 5). Se compone ANTES que el
            // contenido de la lámina para que el orden de foco siga
            // al visual (arriba→abajo); no lo tapa la lámina porque
            // su mitad inferior (24 dp) cae en la zona transparente
            // sobre el `padding(top = 36.dp)` de la columna de
            // contenido, que empieza 12 dp por debajo de la fila.
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = PixelSpacing.ScreenMargin)
                    .offset(y = (-24).dp),
                horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                PixelGlassButton(
                    text = "Configuración",
                    onClick = onOpenConfig,
                    modifier = Modifier
                        .weight(1f)
                        .height(PixelSpacing.ButtonHeight),
                    maxLines = 2,
                    fontSize = 14.sp,
                )
                PixelGlassButton(
                    text = "Calendario",
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .weight(1f)
                        .height(PixelSpacing.ButtonHeight),
                    maxLines = 2,
                    fontSize = 14.sp,
                )
                PixelGlassButton(
                    text = "Estadísticas",
                    onClick = onOpenStatistics,
                    modifier = Modifier
                        .weight(1f)
                        .height(PixelSpacing.ButtonHeight),
                    maxLines = 2,
                    fontSize = 14.sp,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 36.dp),
            ) {
                Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = PixelSpacing.ScreenMargin,
                        end = PixelSpacing.ScreenMargin,
                        bottom = PixelSpacing.StepSmall,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Tus misiones",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.weight(1f),
                )
                PixelActionButton(
                    text = "+ Nueva misión",
                    onClick = { showNewMission = true },
                    modifier = Modifier.height(PixelSpacing.ButtonHeight),
                )
            }

                if (errorMessage != null) {
                    Surface(
                        color = pixelCardElevatedColor(),
                        border = BorderStroke(2.dp, pixelErrorText()),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = PixelSpacing.ScreenMargin,
                                end = PixelSpacing.ScreenMargin,
                                top = PixelSpacing.StepSmall,
                                bottom = PixelSpacing.StepSmall,
                            ),
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            fontSize = 14.sp,
                            color = pixelErrorText(),
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                if (infoMessage != null) {
                    Surface(
                        color = pixelCardElevatedColor(),
                        border = BorderStroke(2.dp, pixelGreenText()),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = PixelSpacing.ScreenMargin,
                                end = PixelSpacing.ScreenMargin,
                                top = PixelSpacing.StepSmall,
                                bottom = PixelSpacing.StepSmall,
                            ),
                    ) {
                        Text(
                            text = infoMessage.orEmpty(),
                            fontSize = 14.sp,
                            color = pixelGreenText(),
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                if (missions.isEmpty() && punishments.isEmpty() && player.lives > 0) {
                    EmptyMissions(
                        onCreateMission = { showNewMission = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                } else {
                    val grouped = missions.groupBy { it.mission.frequency }
                    val orderedFrequencies = listOf(
                        MissionFrequency.DAILY,
                        MissionFrequency.WEEKLY,
                        MissionFrequency.MONTHLY,
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = PixelSpacing.ScreenMargin,
                            end = PixelSpacing.ScreenMargin,
                            top = PixelSpacing.StepMedium,
                            bottom = PixelSpacing.ScrollEndPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                    ) {
                        // Resurrección: solo con 0 vidas (los mercados están cerrados).
                        if (player.lives == 0) {
                            item(key = "resurrection") {
                                ResurrectionCard(
                                    resurrection = resurrection,
                                    busy = pendingResurrection,
                                    onAddOne = { addResurrection(1) },
                                    onComplete = {
                                        // Mínimo 1: si el objetivo ya se alcanzó al bajarlo
                                        // en Configuración, este toque llama al repositorio
                                        // y resucita (corrección B1), no se queda sin salida.
                                        val remaining = (resurrection.targetQty - resurrection.currentQty)
                                            .coerceAtLeast(1)
                                        addResurrection(remaining)
                                    },
                                )
                            }
                        }

                        // Castigos pendientes generados por periodos fallidos.
                        if (punishments.isNotEmpty()) {
                            item(key = "punishments-header") {
                                SectionHeader(label = "Castigos pendientes")
                            }
                            items(
                                items = punishments,
                                key = { "punishment-${it.id}" },
                            ) { punishment ->
                                PunishmentCard(
                                    punishment = punishment,
                                    showShieldButton = shieldQty > 0,
                                    busy = pendingPunishmentId != null,
                                    onComplete = { completePunishment(punishment.id) },
                                    onAnnulWithShield = { annulPunishmentWithShield(punishment.id) },
                                )
                            }
                        }

                        if (missions.isEmpty()) {
                            item(key = "empty-missions") {
                                EmptyMissions(
                                    onCreateMission = { showNewMission = true },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        orderedFrequencies.forEach { frequency ->
                            val sectionMissions = grouped[frequency].orEmpty()
                            if (sectionMissions.isNotEmpty()) {
                                item(key = "header-$frequency") {
                                    SectionHeader(label = sectionLabel(frequency))
                                }
                                items(
                                    items = sectionMissions,
                                    key = { it.mission.id },
                                ) { progress ->
                                    MissionCard(
                                        progress = progress,
                                        busy = pendingMissionId != null ||
                                            busyTimerMissionId != null || busyHealth,
                                        runningSession = timerSessions.firstOrNull {
                                            it.missionId == progress.mission.id &&
                                                it.status == TimerStatus.RUNNING
                                        },
                                        healthSdkAvailable = healthUiState.sdkAvailable,
                                        healthGranted = healthUiState.isGranted(
                                            progress.mission.healthKind,
                                        ),
                                        onAddOne = { addProgress(progress.mission.id, 1) },
                                        onComplete = {
                                            val remaining =
                                                (progress.mission.targetQty - progress.currentQty)
                                                    .coerceAtLeast(0)
                                            if (remaining > 0) {
                                                addProgress(progress.mission.id, remaining)
                                            }
                                        },
                                        onStartTimer = { onStartTimerTapped(progress.mission) },
                                        onCancelTimer = { session -> cancelTimer(session) },
                                        onRefreshHealth = { refreshHealthOnTap() },
                                        onRequestHealthPermission = {
                                            requestHealthPermissionOnTap(progress.mission.healthKind)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewMission) {
        NewMissionDialog(
            onDismiss = { showNewMission = false },
            punishmentDefs = punishmentDefs,
            onCreate = { name, iconKey, frequency, targetQty, punishmentId,
                         verifyType, timerMinutes, healthKind ->
                repository.createMission(
                    name = name,
                    iconKey = iconKey,
                    frequency = frequency,
                    targetQty = targetQty,
                    punishmentId = punishmentId,
                    verifyType = verifyType,
                    timerMinutes = timerMinutes,
                    healthKind = healthKind,
                )
            },
            onSavedCreated = { result ->
                if (result.scheduledTuesday) {
                    infoMessage = "Misión programada: se aplicará el martes"
                    errorMessage = null
                } else {
                    infoMessage = null
                }
            },
            onError = { message ->
                // El diálogo ya muestra el mensaje tal cual; se deja también
                // en Inicio para que siga visible al cerrarlo.
                errorMessage = message
            },
        )
    }
}

private fun sectionLabel(frequency: MissionFrequency): String = when (frequency) {
    MissionFrequency.DAILY -> "Diarias"
    MissionFrequency.WEEKLY -> "Semanales"
    MissionFrequency.MONTHLY -> "Mensuales"
}

/** Frecuencia en español (minúscula) para las tarjetas de castigo. */
internal fun frequencyLabelLower(frequency: MissionFrequency): String = when (frequency) {
    MissionFrequency.DAILY -> "diaria"
    MissionFrequency.WEEKLY -> "semanal"
    MissionFrequency.MONTHLY -> "mensual"
}

/** «hasta el 12 de diciembre de 2026»: fin exclusivo menos un día, en español. */
internal fun punishmentDeadlineLabel(punishment: PendingPunishment): String {
    val lastDay = punishment.deadlineEndExclusive.minusDays(1)
    val formatter = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es"))
    return "hasta el ${lastDay.format(formatter)}"
}

@Composable
private fun PunishmentCard(
    punishment: PendingPunishment,
    showShieldButton: Boolean,
    busy: Boolean,
    onComplete: () -> Unit,
    onAnnulWithShield: () -> Unit,
) {
    Surface(
        color = pixelCardColor(),
        border = BorderStroke(2.dp, pixelErrorText()),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = punishment.punishmentName,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
            )
            Text(
                text = "Misión: ${punishment.missionName}",
                fontSize = 14.sp,
                color = pixelSecondaryText(),
            )
            Text(
                text = "Frecuencia: ${frequencyLabelLower(punishment.sourceFrequency)}",
                fontSize = 14.sp,
                color = pixelSecondaryText(),
            )
            Text(
                text = punishmentDeadlineLabel(punishment),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = pixelErrorText(),
            )
            if (punishment.reduced) {
                Surface(
                    color = PixelColors.GoldAction,
                    shape = RoundedCornerShape(percent = 50),
                ) {
                    Text(
                        text = "A la mitad",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelActionButton(
                    text = "Cumplido",
                    onClick = onComplete,
                    modifier = Modifier
                        .weight(1f)
                        .height(PixelSpacing.ButtonHeight),
                    enabled = !busy,
                )
                if (showShieldButton) {
                    PixelGoldButton(
                        text = "Anular con escudo",
                        onClick = onAnnulWithShield,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(PixelSpacing.ButtonHeight),
                        enabled = !busy,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun ResurrectionCard(
    resurrection: ResurrectionMission,
    busy: Boolean,
    onAddOne: () -> Unit,
    onComplete: () -> Unit,
) {
    Surface(
        color = pixelCardColor(),
        border = BorderStroke(2.dp, pixelPrimaryColor()),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = resurrection.name,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
            )
            Text(
                text = "Progreso: ${resurrection.currentQty} de ${resurrection.targetQty}",
                fontSize = 14.sp,
                color = pixelSecondaryText(),
            )
            PixelProgressBar(
                currentQty = resurrection.currentQty,
                targetQty = resurrection.targetQty,
                completed = resurrection.completed,
            )
            Text(
                text = "Los mercados están cerrados hasta que resucites.",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = pixelErrorText(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelTonalButton(
                    text = "+1",
                    onClick = onAddOne,
                    modifier = Modifier
                        .weight(1f)
                        .height(PixelSpacing.ButtonHeight),
                    enabled = !busy,
                )
                PixelActionButton(
                    text = "Completar",
                    onClick = onComplete,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(PixelSpacing.ButtonHeight),
                    enabled = !busy,
                )
            }
        }
    }
}

@Composable
private fun HomeScene(
    player: Player,
    celebrateKey: Int,
    rewardCoins: Int?,
    rewardKey: Int,
    onRewardAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val sceneWidth = maxWidth
        val sceneHeight = maxHeight

        // HUD flotante sobre la franja superior de la escena (el fondo
        // PLAZA a sangre lo pinta la raíz de HomeScreen detrás de todo).
        // celebrateKey marca el cobro que dispara el vuelo de monedas de abajo.

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(PixelSpacing.ScreenMargin),
        ) {
            // Fila 1 del HUD a todo ancho: corazones izquierda y monedas
            // derecha, ambas píldoras con la misma altura (36 dp) y por tanto
            // la misma línea base.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = pixelGlassColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(percent = 50),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier
                        .height(PixelSpacing.HudPillHeight)
                        .semantics {
                            contentDescription = "Vidas: ${player.lives} de ${GameConfig.maxLives}"
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = PixelSpacing.StepSmall),
                        contentAlignment = Alignment.Center,
                    ) {
                        PixelHearts(
                            lives = player.lives,
                            maxLives = GameConfig.maxLives,
                            heartSize = 20.dp,
                        )
                    }
                }
                CoinCounter(coins = player.coins, streakDays = player.streakDays)
            }
            Spacer(modifier = Modifier.height(PixelSpacing.StepSmall))
            // Fila 2 del HUD a todo ancho: Nivel + barra de XP que ocupa el
            // resto hasta el margen derecho (sin hueco vacío). La racha ya
            // no tiene chip de texto aquí: vive en el segmento del fuego de
            // la píldora de monedas (fila 1), con su semántica completa.
            // El chip de Nivel va acotado (≤120 dp) con el texto en una línea
            // y elipsis si no cabe, para que a 320 dp o con la fuente del
            // sistema ampliada la fila no desborde; el texto completo queda
            // en la semántica del contenedor. La XP es la única con
            // weight(1f) y mínimo 32 dp. A 411 dp y fuente ×1.0 ningún texto
            // llega a su tope y el aspecto se conserva.
            // El hueco entre elementos es el StepSmall (8 dp) del arreglo.
            val (xpInLevel, xpNeeded) = xpProgressInLevel(player)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                StatChip(text = "Nivel ${player.level}", maxWidth = 120.dp)
                Surface(
                    color = pixelGlassColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(percent = 50),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 32.dp)
                        .height(PixelSpacing.HudChipHeight)
                        .semantics {
                            contentDescription = "Experiencia: $xpInLevel de $xpNeeded"
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                horizontal = PixelSpacing.StepSmall,
                                vertical = PixelSpacing.StepSmall,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        PixelProgressBar(
                            currentQty = xpInLevel,
                            targetQty = xpNeeded,
                            completed = false,
                        )
                    }
                }
            }
        }

        // Monedas + texto «+N» que vuelan desde el centro de la escena al
        // contador de monedas (celebrateKey/rewardKey cambian al cobrar).
        val flyingCoins = rewardCoins
        if (flyingCoins != null && flyingCoins > 0) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(rewardKey, celebrateKey) {
                progress.snapTo(0f)
                progress.animateTo(1f, animationSpec = tween(durationMillis = 1150))
                onRewardAnimationFinished()
            }
            val t = progress.value
            val startX = sceneWidth * 0.50f - 11.dp
            val startY = sceneHeight * 0.62f
            val endX = sceneWidth - 64.dp
            val endY = PixelSpacing.ScreenMargin + 7.dp
            repeat(5) { index ->
                val localT = (t * 1.35f - index * 0.09f).coerceIn(0f, 1f)
                val x = startX + (endX - startX) * localT
                val y = startY + (endY - startY) * localT -
                    30.dp * sin(localT * PI.toFloat())
                PixelCoin(
                    modifier = Modifier
                        .offset(x = x, y = y)
                        .size(22.dp)
                        .graphicsLayer { alpha = 1f - localT * 0.25f },
                )
            }
            Text(
                text = "+$flyingCoins",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = pixelGoldText(),
                modifier = Modifier
                    .offset(
                        x = startX + 26.dp,
                        y = startY - 30.dp - 42.dp * t,
                    )
                    .graphicsLayer { alpha = 1f - t },
            )
        }
    }
}

@Composable
private fun CoinCounter(coins: Int, streakDays: Int) {
    // Píldora de monedas con el fuego de la racha dentro (HUD de librería):
    // moneda `ic_coin` junto a la cifra («Monedas: N» en la semántica del
    // contenedor) y, a continuación, el segmento de racha `ic_fire` + días
    // (+ «+X%» si hay bonus) con su semántica completa «Racha: N días».
    // Acotada a 216 dp con textos en una línea y elipsis: ni el contador ni
    // la racha empujan la fila fuera a 320 dp / fuente ×1.3.
    Surface(
        color = pixelGlassColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(percent = 50),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier
            .widthIn(max = 216.dp)
            .height(PixelSpacing.HudPillHeight)
            .semantics {
                contentDescription = "Monedas: $coins"
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = PixelSpacing.StepSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PixelHudCoinIcon(modifier = Modifier.size(19.dp))
                Text(
                    text = coins.toString(),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            PixelStreakSegment(streakDays = streakDays, fontSize = 16.sp)
        }
    }
}

@Composable
private fun StatChip(text: String, maxWidth: Dp) {
    Surface(
        color = pixelGlassColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(percent = 50),
        shadowElevation = pixelCardElevation(),
        // Ancho según contenido pero acotado a [maxWidth]: en pantallas
        // estrechas o con la fuente ampliada el texto se corta con elipsis
        // en vez de empujar la fila fuera de pantalla. El texto completo del
        // chip queda en la descripción del contenedor para accesibilidad.
        modifier = Modifier
            .widthIn(max = maxWidth)
            .height(PixelSpacing.HudChipHeight)
            .semantics { contentDescription = text },
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * XP dentro del nivel actual y XP necesaria para el siguiente, con la misma
 * curva que `Levels` en dominio (solo lectura, sin tocarlo): el nivel `n`
 * necesita `100 * n^1,5` XP y los umbrales son acumulados. `internal` para
 * reutilizar exactamente este cálculo (y su semántica «Experiencia: X de Y»)
 * en la tarjeta del jugador de Perfil, sin duplicar la curva.
 */
internal fun xpProgressInLevel(player: Player): Pair<Int, Int> {
    fun neededFor(level: Int): Int = (100 * level.toDouble().pow(1.5)).roundToInt()
    val level = player.level.coerceAtLeast(1)
    var startOfLevel = 0
    for (n in 1 until level) {
        startOfLevel += neededFor(n)
    }
    val needed = neededFor(level)
    val current = (player.xp - startOfLevel).coerceIn(0, needed)
    return current to needed
}

/** Color suave de la loseta del icono de cada misión. */
private fun missionTileColor(iconKey: String): Color = when (iconKey) {
    "leaf" -> Color(0xFFE3F4DC)
    "water" -> Color(0xFFDFF2FF)
    "book" -> Color(0xFFFFE9E3)
    "walk" -> Color(0xFFFFF0D9)
    "heart" -> Color(0xFFFFE3E8)
    "star", "sun" -> Color(0xFFFFF3C4)
    "moon" -> Color(0xFFE4E4FF)
    else -> Color(0xFFFFF3C4)
}

@Composable
private fun SectionHeader(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = pixelSecondaryText(),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .background(PixelColors.GoldAction, RoundedCornerShape(percent = 50)),
        )
    }
}

@Composable
private fun MissionCard(
    progress: MissionProgress,
    busy: Boolean,
    runningSession: TimerSession? = null,
    healthSdkAvailable: Boolean = false,
    healthGranted: Boolean = false,
    onAddOne: () -> Unit,
    onComplete: () -> Unit,
    onStartTimer: () -> Unit = {},
    onCancelTimer: (TimerSession) -> Unit = {},
    onRefreshHealth: () -> Unit = {},
    onRequestHealthPermission: () -> Unit = {},
) {
    val mission = progress.mission
    val completed = progress.completed
    val remaining = (mission.targetQty - progress.currentQty).coerceAtLeast(0)
    Surface(
        // Completada: mismo fondo de tarjeta del tema, borde verde de acción
        // y check visible en la insignia (el color nunca es el único aviso).
        color = pixelCardColor(),
        border = BorderStroke(
            width = 1.dp,
            color = if (completed) pixelGreenActionColor() else pixelBorderColor(),
        ),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(missionTileColor(mission.iconKey), RoundedCornerShape(18.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PixelMissionIcon(
                        iconKey = mission.iconKey,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = mission.name,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            maxLines = 2,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (completed) {
                            Surface(
                                color = pixelGreenActionColor(),
                                shape = RoundedCornerShape(percent = 50),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(
                                        horizontal = 8.dp,
                                        vertical = 3.dp,
                                    ),
                                ) {
                                    PixelCheckIcon(
                                        modifier = Modifier.size(12.dp),
                                        color = pixelOnGreenActionColor(),
                                    )
                                    Text(
                                        text = "Hecha",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pixelOnGreenActionColor(),
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = if (completed) {
                            "Completada: ${progress.currentQty} de ${mission.targetQty}"
                        } else {
                            "Progreso: ${progress.currentQty} de ${mission.targetQty}" +
                                " · faltan $remaining"
                        },
                        fontSize = 14.sp,
                        color = pixelSecondaryText(),
                    )
                }
            }

            PixelProgressBar(
                currentQty = progress.currentQty,
                targetQty = mission.targetQty,
                completed = completed,
            )

            if (completed) {
                Text(
                    text = "Ya has cobrado la recompensa de este periodo.",
                    fontSize = 14.sp,
                    color = pixelGreenText(),
                )
            }
            when (mission.verifyType) {
                VerifyType.MANUAL -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelTonalButton(
                            text = "+1",
                            onClick = onAddOne,
                            modifier = Modifier
                                .weight(1f)
                                .height(PixelSpacing.ButtonHeight),
                            enabled = !busy && !completed,
                        )
                        PixelActionButton(
                            text = "Completar",
                            onClick = onComplete,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(PixelSpacing.ButtonHeight),
                            enabled = !busy && !completed,
                        )
                    }
                }

                VerifyType.TIMER -> {
                    val session = runningSession
                    if (!completed) {
                        if (session == null) {
                            PixelActionButton(
                                text = "Iniciar temporizador (${mission.timerMinutes} min)",
                                onClick = onStartTimer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !busy,
                            )
                        } else {
                            TimerCountdownText(endsAtEpochMs = session.endsAtEpochMs)
                            PixelPrimaryButton(
                                text = "Cancelar temporizador",
                                onClick = { onCancelTimer(session) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !busy,
                            )
                        }
                    }
                }

                VerifyType.HEALTH_CONNECT -> {
                    Text(
                        text = "Pasos y ejercicio se verifican con Health Connect; " +
                            "no se pueden marcar a mano.",
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = pixelSecondaryText(),
                    )
                    if (!healthSdkAvailable) {
                        Text(
                            text = "Instala Health Connect desde Play Store " +
                                "para verificar esta misión",
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = pixelSecondaryText(),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelTonalButton(
                            text = "Actualizar",
                            onClick = onRefreshHealth,
                            modifier = Modifier
                                .weight(1f)
                                .height(PixelSpacing.ButtonHeight),
                            enabled = !busy,
                        )
                        if (healthSdkAvailable && !healthGranted) {
                            PixelGoldButton(
                                text = "Conceder permiso",
                                onClick = onRequestHealthPermission,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = !busy,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cuenta atrás «mm:ss» de una sesión RUNNING, actualizada cada segundo.
 * Es solo presentación: la verdad de si el temporizador puede completar
 * la decide el repositorio/servicio al llegar `endsAtEpochMs`.
 */
@Composable
private fun TimerCountdownText(endsAtEpochMs: Long) {
    var nowMs by remember(endsAtEpochMs) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(endsAtEpochMs) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val remainingMs = (endsAtEpochMs - nowMs).coerceAtLeast(0L)
    val totalSeconds = remainingMs / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    Text(
        text = String.format(Locale.ROOT, "%02d:%02d", minutes, seconds),
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = pixelPrimaryText(),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EmptyMissions(
    onCreateMission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        PixelMissionIcon(
            iconKey = "star",
            modifier = Modifier.size(72.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Todavía no tienes misiones",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = pixelPrimaryText(),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Crea tu primera misión con el botón «Nueva misión» " +
                "y empieza a ganar monedas para el pueblo.",
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = pixelSecondaryText(),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        PixelActionButton(
            text = "Crear mi primera misión",
            onClick = onCreateMission,
            modifier = Modifier.height(PixelSpacing.ButtonHeight),
        )
    }
}
