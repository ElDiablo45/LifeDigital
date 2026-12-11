package com.dblife.app.ui.screens

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.CosmeticCatalog
import com.dblife.app.domain.CosmeticState
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.Levels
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
import com.dblife.app.ui.components.PixelCoin
import com.dblife.app.ui.components.PixelHearts
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.components.PixelProgressBar
import com.dblife.app.ui.components.PixelShopIcon
import com.dblife.app.ui.components.Scene3DCharacter
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pantalla de Inicio (Fase 1): escena de pueblo/granja con la cabecera HUD
 * (corazones, monedas, nivel y racha) y las misiones del periodo agrupadas
 * por frecuencia. El avatar 3D sencillo vuelve a la escena (Fase 5) con el
 * atuendo equipado y animación por eventos (Idle/Jump_Idle/Hit_A/Death_A/
 * Lie_Idle); las monedas siguen volando al contador al cobrar una
 * recompensa. Calendario y Estadísticas se abren desde aquí, junto a
 * Configuración.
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
    val cosmetics by repository.cosmetics.collectAsStateWithLifecycle(
        initialValue = CosmeticState(),
    )
    val equippedClothesDef = CosmeticCatalog.item(cosmetics.equippedClothes)
        ?: CosmeticCatalog.item(CosmeticCatalog.ROGUE)
    val equippedAccessoryDef = cosmetics.equippedAccessory?.let { accessoryKey ->
        CosmeticCatalog.equippableDef(accessoryKey)
    }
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

    // Personaje 3D: gesto transitorio por evento de juego (sin bucle).
    // Mientras hay uno activo manda sobre el estado base; al cabo de su
    // duración se vuelve al estado base según las vidas actuales. Cada
    // evento nuevo incrementa la clave y cancela el retraso anterior, así
    // que ningún gesto queda pegado si llega otro a mitad.
    var transientAnimationName by remember { mutableStateOf<String?>(null) }
    var transientDurationMs by remember { mutableIntStateOf(0) }
    var transientKey by remember { mutableIntStateOf(0) }
    var lastSeenLives by remember { mutableStateOf<Int?>(null) }

    fun showTransientAnimation(name: String, durationMs: Int) {
        transientAnimationName = name
        transientDurationMs = durationMs
        transientKey++
    }

    LaunchedEffect(transientKey) {
        if (transientAnimationName != null && transientDurationMs > 0) {
            delay(transientDurationMs.toLong())
            transientAnimationName = null
        }
    }

    // Perder una vida: gesto de daño y, si las vidas llegan a 0, caída. Se
    // detecta comparando con el último valor visto, así que también salta
    // cuando la liquidación al abrir Inicio resta la vida. La primera
    // lectura solo fija la referencia, sin gesto.
    LaunchedEffect(player.lives) {
        val previousLives = lastSeenLives
        if (previousLives != null && player.lives < previousLives) {
            if (player.lives == 0) {
                showTransientAnimation("Death_A", 1800)
            } else {
                showTransientAnimation("Hit_A", 1200)
            }
        }
        lastSeenLives = player.lives
    }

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
                    // «Jump_Idle» y no «Cheer»: Cheer trae desplazamiento de
                    // raíz que aleja al personaje de la cámara.
                    showTransientAnimation("Jump_Idle", 1600)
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
                    showTransientAnimation("Jump_Idle", 1800)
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

    // Estado base del personaje 3D según las vidas; el gesto transitorio por
    // evento (si hay uno en curso) tiene prioridad y va sin bucle.
    val baseCharacterAnimation = if (player.lives == 0) "Lie_Idle" else "Idle"
    val characterAnimationName = transientAnimationName ?: baseCharacterAnimation
    val characterAnimationLoop = transientAnimationName == null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PixelColors.Parchment),
    ) {
        HomeScene(
            player = player,
            celebrateKey = celebrateKey,
            characterAnimationName = characterAnimationName,
            characterAnimationLoop = characterAnimationLoop,
            characterModelAsset = equippedClothesDef?.modelAsset ?: "models/Rogue.glb",
            accessoryIconKey = equippedAccessoryDef?.iconKey,
            accessoryTitle = equippedAccessoryDef?.title,
            rewardCoins = rewardCoins,
            rewardKey = rewardKey,
            onRewardAnimationFinished = { rewardCoins = null },
            modifier = Modifier
                .fillMaxWidth()
                .height(248.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = PixelSpacing.ScreenMargin,
                    end = PixelSpacing.ScreenMargin,
                    top = PixelSpacing.StepMedium,
                    bottom = PixelSpacing.StepSmall,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Tus misiones",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { showNewMission = true },
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.GreenAction,
                    contentColor = PixelColors.Cream,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(text = "+ Nueva misión", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Configuración se abre desde Inicio (sin 4ª pestaña) y está siempre visible.
        Button(
            onClick = onOpenConfig,
            shape = RoundedCornerShape(percent = 50),
            colors = ButtonDefaults.buttonColors(
                containerColor = PixelColors.ShopPurpleTop,
                contentColor = PixelColors.Cream,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PixelSpacing.ScreenMargin)
                .height(PixelSpacing.ButtonHeight),
        ) {
            Text(text = "Configuración", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }

        // Calendario y Estadísticas (Fase 5): misma altura que Configuración
        // y mismo ritmo de PixelSpacing, en su propia fila.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = PixelSpacing.ScreenMargin,
                    end = PixelSpacing.ScreenMargin,
                    top = PixelSpacing.StepSmall,
                ),
            horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
        ) {
            Button(
                onClick = onOpenCalendar,
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.GreenDark,
                    contentColor = PixelColors.Cream,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(PixelSpacing.ButtonHeight),
            ) {
                Text(text = "Calendario", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onOpenStatistics,
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.WoodMid,
                    contentColor = PixelColors.Cream,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(PixelSpacing.ButtonHeight),
            ) {
                Text(text = "Estadísticas", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (errorMessage != null) {
            Surface(
                color = PixelColors.Cream,
                border = BorderStroke(2.dp, PixelColors.ErrorRed),
                shape = RoundedCornerShape(24.dp),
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
                    color = PixelColors.ErrorRed,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        if (infoMessage != null) {
            Surface(
                color = PixelColors.Cream,
                border = BorderStroke(2.dp, PixelColors.GreenDark),
                shape = RoundedCornerShape(24.dp),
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
                    color = PixelColors.GreenDark,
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
        color = PixelColors.CardWhite,
        border = BorderStroke(2.dp, PixelColors.ErrorRed),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 3.dp,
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
                color = PixelColors.Ink,
            )
            Text(
                text = "Misión: ${punishment.missionName}",
                fontSize = 14.sp,
                color = PixelColors.WoodDark,
            )
            Text(
                text = "Frecuencia: ${frequencyLabelLower(punishment.sourceFrequency)}",
                fontSize = 14.sp,
                color = PixelColors.WoodDark,
            )
            Text(
                text = punishmentDeadlineLabel(punishment),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.ErrorRed,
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
                Button(
                    onClick = onComplete,
                    enabled = !busy,
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.GreenAction,
                        contentColor = PixelColors.Cream,
                        disabledContainerColor = PixelColors.DisabledBg,
                        disabledContentColor = PixelColors.DisabledInk,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(PixelSpacing.ButtonHeight),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(text = "Cumplido", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (showShieldButton) {
                    Button(
                        onClick = onAnnulWithShield,
                        enabled = !busy,
                        shape = RoundedCornerShape(percent = 50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixelColors.GoldAction,
                            contentColor = PixelColors.Ink,
                            disabledContainerColor = PixelColors.DisabledBg,
                            disabledContentColor = PixelColors.DisabledInk,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(PixelSpacing.ButtonHeight),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "Anular con escudo",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                        )
                    }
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
        color = PixelColors.CardWhite,
        border = BorderStroke(2.dp, PixelColors.ShopPurpleTop),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 3.dp,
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
                color = PixelColors.Ink,
            )
            Text(
                text = "Progreso: ${resurrection.currentQty} de ${resurrection.targetQty}",
                fontSize = 14.sp,
                color = PixelColors.WoodDark,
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
                color = PixelColors.ErrorRed,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAddOne,
                    enabled = !busy,
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.WoodMid,
                        contentColor = PixelColors.Cream,
                        disabledContainerColor = PixelColors.DisabledBg,
                        disabledContentColor = PixelColors.DisabledInk,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(PixelSpacing.ButtonHeight),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(text = "+1", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onComplete,
                    enabled = !busy,
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.GoldAction,
                        contentColor = PixelColors.Ink,
                        disabledContainerColor = PixelColors.DisabledBg,
                        disabledContentColor = PixelColors.DisabledInk,
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(PixelSpacing.ButtonHeight),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(text = "Completar", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HomeScene(
    player: Player,
    celebrateKey: Int,
    characterAnimationName: String,
    characterAnimationLoop: Boolean,
    characterModelAsset: String,
    accessoryIconKey: String?,
    accessoryTitle: String?,
    rewardCoins: Int?,
    rewardKey: Int,
    onRewardAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val sceneWidth = maxWidth
        val sceneHeight = maxHeight

        // Fondo de pueblo/granja y HUD.
        // celebrateKey marca el cobro que dispara el vuelo de monedas de abajo.
        PixelBackground(modifier = Modifier.fillMaxSize())

        // Personaje principal 3D en el mismo hueco que ocupaba el 3D en la
        // integración anterior (centrado abajo, 112×168 dp, encuadre ya
        // validado en reposo). El pixel queda como reserva dentro de
        // Scene3DCharacter: mientras carga el modelo y en Robolectric, donde
        // recibe las mismas vidas/celebración de siempre.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(112.dp)
                .height(168.dp),
        ) {
            Scene3DCharacter(
                animationName = characterAnimationName,
                animationLoop = characterAnimationLoop,
                fallbackLives = player.lives,
                fallbackCelebrateKey = celebrateKey,
                modelAsset = characterModelAsset,
                modifier = Modifier.fillMaxSize(),
            )
            // Accesorio equipado como insignia con su icono en una esquina
            // del escenario del personaje (solo si hay accesorio equipado).
            if (accessoryIconKey != null) {
                Surface(
                    color = PixelColors.CardWhite.copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, PixelColors.GoldAction),
                    shape = RoundedCornerShape(percent = 50),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(40.dp)
                        .padding(2.dp)
                        .semantics {
                            contentDescription =
                                "Accesorio equipado: ${accessoryTitle ?: accessoryIconKey}"
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        PixelShopIcon(
                            iconKey = accessoryIconKey,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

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
                    color = PixelColors.ShopPurpleDark.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(percent = 50),
                    shadowElevation = 4.dp,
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
                CoinCounter(coins = player.coins)
            }
            Spacer(modifier = Modifier.height(PixelSpacing.StepSmall))
            // Fila 2 del HUD a todo ancho: Nivel + Racha + barra de XP que
            // ocupa el resto hasta el margen derecho (sin hueco vacío).
            val (xpInLevel, xpNeeded) = xpProgressInLevel(player)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                StatChip(text = "Nivel ${player.level}")
                // Bonus de racha (Fase 5): solo se añade «· +X%» si el bonus
                // es > 0; con racha 0 el texto queda «Racha: 0 días» intacto.
                val streakBonus = Levels.streakBonusPercent(player.streakDays)
                val streakText = if (player.streakDays == 1) {
                    "Racha: 1 día"
                } else {
                    "Racha: ${player.streakDays} días"
                }
                StatChip(
                    text = if (streakBonus > 0) {
                        "$streakText · +$streakBonus%"
                    } else {
                        streakText
                    },
                )
                Surface(
                    color = PixelColors.ShopPurpleDark.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(percent = 50),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .weight(1f)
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
                color = PixelColors.CoinDark,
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
private fun CoinCounter(coins: Int) {
    Surface(
        color = PixelColors.ShopPurpleDark.copy(alpha = 0.78f),
        shape = RoundedCornerShape(percent = 50),
        shadowElevation = 4.dp,
        modifier = Modifier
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PixelCoin(modifier = Modifier.size(22.dp))
            Text(
                text = coins.toString(),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Cream,
            )
        }
    }
}

@Composable
private fun StatChip(text: String) {
    Surface(
        color = PixelColors.ShopPurpleDark.copy(alpha = 0.72f),
        shape = RoundedCornerShape(percent = 50),
        shadowElevation = 3.dp,
        modifier = Modifier.height(PixelSpacing.HudChipHeight),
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
                color = PixelColors.Cream,
                maxLines = 1,
            )
        }
    }
}

/**
 * XP dentro del nivel actual y XP necesaria para el siguiente, con la misma
 * curva que `Levels` en dominio (solo lectura, sin tocarlo): el nivel `n`
 * necesita `100 * n^1,5` XP y los umbrales son acumulados.
 */
private fun xpProgressInLevel(player: Player): Pair<Int, Int> {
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
            color = PixelColors.WoodDark,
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
        color = if (completed) Color(0xFFEFF8E4) else PixelColors.CardWhite,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (completed) PixelColors.GreenDark else Color(0xFFE8DCC8),
        ),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 3.dp,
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
                            color = PixelColors.Ink,
                            maxLines = 2,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (completed) {
                            Surface(
                                color = PixelColors.GreenAction,
                                shape = RoundedCornerShape(percent = 50),
                            ) {
                                Text(
                                    text = "Hecha",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PixelColors.Cream,
                                    modifier = Modifier.padding(
                                        horizontal = 8.dp,
                                        vertical = 3.dp,
                                    ),
                                )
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
                        color = PixelColors.WoodDark,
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
                    color = PixelColors.GreenDark,
                )
            }
            when (mission.verifyType) {
                VerifyType.MANUAL -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onAddOne,
                            enabled = !busy && !completed,
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.WoodMid,
                                contentColor = PixelColors.Cream,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(PixelSpacing.ButtonHeight),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(text = "+1", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onComplete,
                            enabled = !busy && !completed,
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.GoldAction,
                                contentColor = PixelColors.Ink,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(PixelSpacing.ButtonHeight),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(text = "Completar", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                VerifyType.TIMER -> {
                    val session = runningSession
                    if (!completed) {
                        if (session == null) {
                            Button(
                                onClick = onStartTimer,
                                enabled = !busy,
                                shape = RoundedCornerShape(percent = 50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PixelColors.GreenAction,
                                    contentColor = PixelColors.Cream,
                                    disabledContainerColor = PixelColors.DisabledBg,
                                    disabledContentColor = PixelColors.DisabledInk,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PixelSpacing.ButtonHeight),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Iniciar temporizador (${mission.timerMinutes} min)",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            TimerCountdownText(endsAtEpochMs = session.endsAtEpochMs)
                            Button(
                                onClick = { onCancelTimer(session) },
                                enabled = !busy,
                                shape = RoundedCornerShape(percent = 50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PixelColors.ShopPurpleTop,
                                    contentColor = PixelColors.Cream,
                                    disabledContainerColor = PixelColors.DisabledBg,
                                    disabledContentColor = PixelColors.DisabledInk,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PixelSpacing.ButtonHeight),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Cancelar temporizador",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                VerifyType.HEALTH_CONNECT -> {
                    Text(
                        text = "Pasos y ejercicio se verifican con Health Connect; " +
                            "no se pueden marcar a mano.",
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = PixelColors.WoodDark,
                    )
                    if (!healthSdkAvailable) {
                        Text(
                            text = "Instala Health Connect desde Play Store " +
                                "para verificar esta misión",
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = PixelColors.WoodDark,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRefreshHealth,
                            enabled = !busy,
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.WoodMid,
                                contentColor = PixelColors.Cream,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(PixelSpacing.ButtonHeight),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(text = "Actualizar", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        if (healthSdkAvailable && !healthGranted) {
                            Button(
                                onClick = onRequestHealthPermission,
                                enabled = !busy,
                                shape = RoundedCornerShape(percent = 50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PixelColors.GoldAction,
                                    contentColor = PixelColors.Ink,
                                    disabledContainerColor = PixelColors.DisabledBg,
                                    disabledContentColor = PixelColors.DisabledInk,
                                ),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(PixelSpacing.ButtonHeight),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Conceder permiso",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                )
                            }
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
        color = PixelColors.Ink,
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
            color = PixelColors.Ink,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Crea tu primera misión con el botón «Nueva misión» " +
                "y empieza a ganar monedas para el pueblo.",
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = PixelColors.WoodDark,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onCreateMission,
            shape = RoundedCornerShape(percent = 50),
            colors = ButtonDefaults.buttonColors(
                containerColor = PixelColors.GreenAction,
                contentColor = PixelColors.Cream,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier.height(PixelSpacing.ButtonHeight),
        ) {
            Text(
                text = "Crear mi primera misión",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
