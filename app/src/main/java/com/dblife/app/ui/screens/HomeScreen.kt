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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.R
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.Mission
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.MissionProgress
import com.dblife.app.domain.PendingPunishment
import com.dblife.app.domain.Player
import com.dblife.app.domain.PunishmentStatus
import com.dblife.app.domain.PlayerEffects
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.ShopCatalog
import com.dblife.app.domain.ShopEffectType
import com.dblife.app.domain.TimerSession
import com.dblife.app.domain.TimerStatus
import com.dblife.app.domain.VerifyType
import com.dblife.app.system.timer.TimerService
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.dblife.app.ui.components.CharacterImage
import com.dblife.app.ui.components.PixelCheckIcon
import com.dblife.app.ui.components.PixelHudCoinIcon
import com.dblife.app.ui.components.PixelLockIcon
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
import com.dblife.app.ui.components.pixelActionColor
import com.dblife.app.ui.components.pixelOnActionColor
import com.dblife.app.ui.components.pixelCardElevatedColor
import com.dblife.app.ui.components.pixelPrimaryColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.PixelPrimaryButton
import com.dblife.app.ui.components.PixelActionButton
import com.dblife.app.ui.components.PixelTonalButton
import com.dblife.app.ui.components.nextWeekdayNameInSpanish

/**
 * Pantalla de Inicio (UI profesional): fondo plano `background`, cabecera
 * compacta con espacio superior que NO scrollea (fila de saldo discreta con
 * iconos Lucide —corazón con conteo, moneda con cifra y fuego de racha—,
 * «Nivel N» + barra XP fina azul y hueco reservado de ~168 dp para la
 * imagen del personaje (la elegida en Configuración si la hay; si no, el
 * personaje por defecto incluido en la app); los accesos a
 * Configuración, Calendario y Estadísticas viven solo en Perfil) y,
 * debajo, la lista de misiones scrolleable a
 * todo el alto restante. Las monedas siguen volando al contador al cobrar
 * una recompensa.
 */
@Composable
fun HomeScreen(
    repository: GameRepository,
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
    // Bloqueo por castigo pendiente (solo UI): con al menos un castigo
    // PENDING se bloquean las acciones de misión (completar, +1, temporizador,
    // salud y crear misión) con candado visible en la tarjeta. Quedan
    // operativas las tarjetas de castigo (la salida), la resurrección, los
    // avisos de efectos y toda la lectura. El Flow ya solo emite PENDING;
    // el `any` lo deja explícito.
    val punishmentBlocked = punishments.any { it.status == PunishmentStatus.PENDING }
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
    // Efectos activos de objetos del mercado para los avisos de la cabecera
    // de Inicio (`buildActiveEffectNotices`): el repositorio ya caduca los
    // boosts al pasar su instante; aquí solo se pinta lo vigente.
    val effects by repository.effects.collectAsStateWithLifecycle(
        initialValue = PlayerEffects(),
    )
    // Imagen del personaje elegida en Configuración (null si no hay ninguna):
    // se pinta en el hueco reservado de la cabecera, sin dibujar nada si falta.
    val characterImagePath by repository.characterImagePath.collectAsStateWithLifecycle(
        initialValue = null,
    )
    // Catálogo completo (BD v10) para resolver el PRIMER objeto disponible
    // de cada efecto en orden serie→propio (los borrados con stock cuentan:
    // por eso `shopItemsIncludingDeleted`, no el catálogo visible).
    val allShopItems by repository.shopItemsIncludingDeleted.collectAsStateWithLifecycle(
        initialValue = ShopCatalog.items,
    )
    // Día siguiente al de edición (BD v11) para los avisos de programación.
    val editWeekday by repository.editWeekday.collectAsStateWithLifecycle(
        initialValue = 1,
    )
    val nextWeekdayName = nextWeekdayNameInSpanish(editWeekday)
    fun firstOwnedItemWithEffect(effectType: ShopEffectType) =
        allShopItems.firstOrNull { item ->
            item.effectType == effectType &&
                (inventory.firstOrNull { it.itemKey == item.key }?.quantity ?: 0) > 0
        }
    val firstAnnulItem = firstOwnedItemWithEffect(ShopEffectType.ANNUL_PUNISHMENT)
    val firstSacrificeItem = firstOwnedItemWithEffect(ShopEffectType.SACRIFICE_LIFE)

    // Avisos de efectos activos (cabecera de Inicio, sobre el personaje):
    // ticker de presentación de 20 s sobre la MISMA fuente que ya usan la
    // tira del Mercado/Inventario y la cuenta atrás del temporizador
    // (`System.currentTimeMillis()`; en la app real el reloj del dominio es
    // `SystemClock`, así que ambas lecturas coinciden). Es solo
    // presentación: la verdad de si un efecto aplica la decide el
    // repositorio al activar/usar/liquidar.
    var effectsNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000L)
            effectsNowMs = System.currentTimeMillis()
        }
    }
    val activeEffectNotices = remember(effects, effectsNowMs) {
        buildActiveEffectNotices(effects, effectsNowMs)
    }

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
    // Objetivos del sacrificio pendientes de confirmación (coste visible
    // de 1 vida antes de ejecutar): misión o castigo, nunca ambos a la vez.
    var sacrificeMissionTarget by remember { mutableStateOf<MissionProgress?>(null) }
    var sacrificePunishmentTarget by remember { mutableStateOf<PendingPunishment?>(null) }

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

    // Si el castigo aparece con el diálogo de nueva misión o el de
    // sacrificio de una MISIÓN abiertos, se cierran: ambas acciones están
    // bloqueadas hasta cumplirlo. El sacrificio de un CASTIGO sí se
    // conserva abierto (sacrificar para anularlo es una vía de salida).
    LaunchedEffect(punishmentBlocked) {
        if (punishmentBlocked) {
            showNewMission = false
            sacrificeMissionTarget = null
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
        val item = firstAnnulItem ?: return
        val isSeriesShield = item.key == ShopCatalog.SHIELD
        pendingPunishmentId = punishmentId
        scope.launch {
            try {
                // Consume por efecto en orden serie→propio: es el mismo
                // objeto que anuncia el botón (su título si es propio).
                val done = repository.useShieldOnPunishment(punishmentId)
                errorMessage = null
                infoMessage = if (done) {
                    if (isSeriesShield) {
                        "Castigo anulado con escudo."
                    } else {
                        "Castigo anulado con ${item.title}."
                    }
                } else {
                    if (isSeriesShield) {
                        "No se pudo anular el castigo con escudo."
                    } else {
                        "No se pudo anular el castigo con ${item.title}."
                    }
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

    fun sacrificeCompleteMission(progress: MissionProgress) {
        if (pendingMissionId != null) return
        val item = firstSacrificeItem ?: return
        pendingMissionId = progress.mission.id
        scope.launch {
            try {
                val done = repository.sacrificeCompleteMission(
                    item.key,
                    progress.mission.id,
                )
                errorMessage = null
                infoMessage = if (done) {
                    "Misión completada con sacrificio de 1 vida."
                } else {
                    "No se pudo completar la misión con sacrificio."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo completar la misión con sacrificio."
            } finally {
                pendingMissionId = null
            }
        }
    }

    fun sacrificeAnnulPunishment(punishment: PendingPunishment) {
        if (pendingPunishmentId != null) return
        val item = firstSacrificeItem ?: return
        pendingPunishmentId = punishment.id
        scope.launch {
            try {
                val done = repository.sacrificeAnnulPunishment(item.key, punishment.id)
                errorMessage = null
                infoMessage = if (done) {
                    "Castigo anulado con sacrificio de 1 vida."
                } else {
                    "No se pudo anular el castigo con sacrificio."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo anular el castigo con sacrificio."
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

    val (xpInLevel, xpNeeded) = xpProgressInLevel(player)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor())
            .clipToBounds(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Cabecera compacta con espacio superior (no scrollea): saldo
            // discreto, Nivel + XP fina y accesos neutros. Debajo, la lista
            // de misiones ocupa todo el alto restante y scrollea.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = PixelSpacing.ScreenMargin,
                        end = PixelSpacing.ScreenMargin,
                        top = PixelSpacing.StepLarge,
                    ),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                // Saludo con el nombre del jugador (configuración inicial
                // guiada): texto visible en la cabecera solo si hay nombre;
                // en partidas anteriores a BD v8 queda vacío y no se pinta.
                if (player.displayName.isNotBlank()) {
                    Text(
                        text = "Hola, ${player.displayName.trim()}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Fila de saldo discreta: corazón Lucide (relleno con vidas,
                // contorno a 0) con conteo, moneda Lucide con cifra y fuego
                // de racha con su semántica completa «Racha: N días…». Cada
                // segmento conserva su descripción accesible («Vidas: X de
                // 5», «Monedas: N») y acota sus textos a una línea.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                ) {
                    Row(
                        modifier = Modifier.semantics {
                            contentDescription = "Vidas: ${player.lives} de ${GameConfig.maxLives}"
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (player.lives > 0) {
                                    R.drawable.ic_lucide_heart_filled
                                } else {
                                    R.drawable.ic_lucide_heart
                                },
                            ),
                            contentDescription = null,
                            tint = if (player.lives > 0) {
                                PixelColors.Danger
                            } else {
                                PixelColors.TextMuted
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = player.lives.toString(),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        modifier = Modifier.semantics {
                            contentDescription = "Monedas: ${player.coins}"
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PixelHudCoinIcon(modifier = Modifier.size(20.dp))
                        Text(
                            text = player.coins.toString(),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    PixelStreakSegment(streakDays = player.streakDays, fontSize = 15.sp)
                }

                // Nivel acotado (≤120 dp, elipsis; texto completo en la
                // semántica del contenedor) + XP fina a todo el resto
                // (mínimo 32 dp): cotas anti-desborde B1 de la cabecera.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 120.dp)
                            .height(PixelSpacing.HudChipHeight)
                            .semantics {
                                contentDescription = "Nivel ${player.level}"
                            },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "Nivel ${player.level}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 32.dp)
                            .height(PixelSpacing.HudChipHeight)
                            .semantics {
                                contentDescription = "Experiencia: $xpInLevel de $xpNeeded"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        PixelProgressBar(
                            currentQty = xpInLevel,
                            targetQty = xpNeeded,
                            completed = false,
                        )
                    }
                }

                // Avisos de efectos activos (uno por efecto vigente, sin
                // hueco si no hay ninguno): van arriba del todo, tras el
                // saldo y Nivel/XP y ANTES del personaje, dentro de la
                // cabecera que no scrollea, como el resto de avisos de
                // Inicio. Al expirar un efecto su aviso desaparece solo
                // (filtro `> ahora` de `buildActiveEffectNotices`, con el
                // ticker de 20 s y cada emisión del Flow de efectos).
                activeEffectNotices.forEach { notice ->
                    ActiveEffectNoticeCard(notice)
                }

                // Hueco del personaje: alto reservado fijo de ~168 dp a
                // todo ancho bajo Nivel/XP (los accesos a
                // Configuración/Calendario/Estadísticas viven solo en
                // Perfil). Muestra la imagen elegida en Configuración →
                // Personaje si hay ruta guardada y, si no, el personaje
                // por defecto incluido en la app (precedencia en
                // `CharacterImage`); la cabecera no colapsa nunca y el
                // único «salto» al cambiarla es el propio hueco, sin mover
                // saldo ni la lista que scrollea debajo. Solo se ve vacío
                // si una imagen propia guardada no se puede decodificar.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CharacterImage(
                        path = characterImagePath,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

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
                    color = pixelPrimaryText(),
                    modifier = Modifier.weight(1f),
                )
                PixelActionButton(
                    text = "+ Nueva misión",
                    onClick = { showNewMission = true },
                    modifier = Modifier.height(PixelSpacing.ButtonHeight),
                    enabled = !punishmentBlocked,
                )
            }

            if (errorMessage != null) {
                Surface(
                    color = pixelCardElevatedColor(),
                    border = BorderStroke(1.dp, pixelErrorText()),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = PixelSpacing.ScreenMargin,
                            end = PixelSpacing.ScreenMargin,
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
                    border = BorderStroke(1.dp, pixelGreenText()),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = PixelSpacing.ScreenMargin,
                            end = PixelSpacing.ScreenMargin,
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
                                annulButtonLabel = firstAnnulItem?.let { item ->
                                    if (item.key == ShopCatalog.SHIELD) {
                                        "Anular con escudo"
                                    } else {
                                        "Anular con ${item.title}"
                                    }
                                },
                                sacrificeItemTitle = firstSacrificeItem?.title,
                                busy = pendingPunishmentId != null,
                                onComplete = { completePunishment(punishment.id) },
                                onAnnulWithShield = { annulPunishmentWithShield(punishment.id) },
                                onAnnulWithSacrifice = {
                                    sacrificePunishmentTarget = punishment
                                },
                            )
                        }
                    }

                    if (missions.isEmpty()) {
                        item(key = "empty-missions") {
                            EmptyMissions(
                                onCreateMission = { showNewMission = true },
                                modifier = Modifier.fillMaxWidth(),
                                createEnabled = !punishmentBlocked,
                            )
                        }
                    }

                    // Cabeceras de las tres frecuencias siempre que haya
                    // misiones en pantalla: si queda alguna misión en otra
                    // sección, la vacía muestra su contador «0/0» junto a su
                    // cabecera. Sin ninguna misión manda el estado vacío de
                    // arriba (sin cabeceras colgantes). El contador se
                    // calcula en presentación desde los estados ya pintados
                    // por fila: hechas = de la frecuencia con `completed`
                    // ahora; total = nº de misiones de la frecuencia.
                    if (missions.isNotEmpty()) {
                        orderedFrequencies.forEach { frequency ->
                            val rawSectionMissions = grouped[frequency].orEmpty()
                            // Orden solo de presentación en Inicio: primero
                            // las pendientes y al final las completadas de
                            // la sección. Estable (filter conserva el orden
                            // relativo dentro de cada grupo); el dominio y
                            // el repositorio no cambian.
                            val sectionMissions =
                                rawSectionMissions.filter { !it.completed } +
                                    rawSectionMissions.filter { it.completed }
                            item(key = "header-$frequency") {
                                SectionHeader(
                                    label = sectionLabel(frequency),
                                    completedCount = sectionMissions.count { it.completed },
                                    totalCount = sectionMissions.size,
                                )
                            }
                            items(
                                items = sectionMissions,
                                key = { it.mission.id },
                            ) { progress ->
                                MissionCard(
                                    progress = progress,
                                    busy = pendingMissionId != null ||
                                        busyTimerMissionId != null || busyHealth,
                                    blockedByPunishment = punishmentBlocked,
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
                                    sacrificeItemTitle = if (progress.completed) {
                                        null
                                    } else {
                                        firstSacrificeItem?.title
                                    },
                                    onSacrifice = {
                                        sacrificeMissionTarget = progress
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Monedas + texto «+N» que vuelan desde el centro de la pantalla
        // hasta el contador de monedas de la cabecera (celebrateKey/
        // rewardKey cambian al cobrar). Animación funcional conservada.
        val flyingCoins = rewardCoins
        if (flyingCoins != null && flyingCoins > 0) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(rewardKey, celebrateKey) {
                progress.snapTo(0f)
                progress.animateTo(1f, animationSpec = tween(durationMillis = 1150))
                rewardCoins = null
            }
            val t = progress.value
            val startX = maxWidth * 0.50f - 11.dp
            val startY = maxHeight * 0.55f
            val endX = maxWidth - 72.dp
            val endY = PixelSpacing.StepLarge + 2.dp
            repeat(5) { index ->
                val localT = (t * 1.35f - index * 0.09f).coerceIn(0f, 1f)
                val x = startX + (endX - startX) * localT
                val y = startY + (endY - startY) * localT -
                    30.dp * sin(localT * PI.toFloat())
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_circle_dollar_sign),
                    contentDescription = null,
                    tint = PixelColors.TextPrimary,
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
                color = PixelColors.TextPrimary,
                modifier = Modifier
                    .offset(
                        x = startX + 26.dp,
                        y = startY - 30.dp - 42.dp * t,
                    )
                    .graphicsLayer { alpha = 1f - t },
            )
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
                    infoMessage = "Misión programada: se aplicará el $nextWeekdayName"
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

    // Confirmación del sacrificio: el coste (−1 vida y 1 unidad del objeto)
    // se ve ANTES de ejecutar, tanto al completar una misión como al anular
    // un castigo. Al confirmar se llama al repositorio con el primer objeto
    // SACRIFICE_LIFE disponible (serie→propio).
    val missionSacrificeTarget = sacrificeMissionTarget
    val punishmentSacrificeTarget = sacrificePunishmentTarget
    if (missionSacrificeTarget != null || punishmentSacrificeTarget != null) {
        val sacrificeTitle = firstSacrificeItem?.title ?: "el sacrificio"
        AlertDialog(
            onDismissRequest = {
                sacrificeMissionTarget = null
                sacrificePunishmentTarget = null
            },
            containerColor = pixelCardElevatedColor(),
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = if (missionSacrificeTarget != null) {
                        "Completar con sacrificio"
                    } else {
                        "Anular con sacrificio"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                )
            },
            text = {
                Text(
                    text = if (missionSacrificeTarget != null) {
                        "Se completará «${missionSacrificeTarget.mission.name}» " +
                            "al instante y cobrarás su recompensa normal. " +
                            "Coste: −1 vida y 1 unidad de «$sacrificeTitle»."
                    } else if (punishmentSacrificeTarget != null) {
                        "Se anulará el castigo «${punishmentSacrificeTarget.punishmentName}» " +
                            "sin pagar nada. " +
                            "Coste: −1 vida y 1 unidad de «$sacrificeTitle»."
                    } else {
                        ""
                    },
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = pixelSecondaryText(),
                )
            },
            confirmButton = {
                PixelActionButton(
                    text = "Sí, sacrificar 1 vida",
                    onClick = {
                        val missionTarget = missionSacrificeTarget
                        val punishmentTarget = punishmentSacrificeTarget
                        sacrificeMissionTarget = null
                        sacrificePunishmentTarget = null
                        if (missionTarget != null) {
                            sacrificeCompleteMission(missionTarget)
                        } else if (punishmentTarget != null) {
                            sacrificeAnnulPunishment(punishmentTarget)
                        }
                    },
                    modifier = Modifier.height(PixelSpacing.ButtonHeight),
                    enabled = firstSacrificeItem != null &&
                        pendingMissionId == null && pendingPunishmentId == null,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        sacrificeMissionTarget = null
                        sacrificePunishmentTarget = null
                    },
                ) {
                    Text(
                        text = "Cancelar",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelSecondaryText(),
                    )
                }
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

/**
 * Aviso de un efecto activo para la cabecera de Inicio: título visible
 * («Efecto · <Nombre>»), secundario con la duración o el estado, la
 * descripción accesible completa (nombre + tiempo restante) y el icono
 * Lucide del efecto.
 */
internal data class ActiveEffectNotice(
    val primaryText: String,
    val secondaryText: String,
    val semanticsDescription: String,
    val iconRes: Int,
)

/**
 * Efectos vigentes de [effects] en el instante de presentación [nowMs],
 * en el orden en que se apilan en Inicio. Puro y sin Android (salvo las
 * constantes de recursos): la caducidad es el filtro `> ahora` (y, para
 * los efectos por día, la comparación con el día de [nowMs]`), así que al
 * pasar el instante el aviso desaparece sin tocar el dominio, que ya
 * caduca los efectos al activar/usar/liquidar. Con la lógica del repo:
 *
 * - Doble XP y Doble monedas: fin = inicio de mañana de la activación
 *   (`activateCoffee`/`activateItem`); cuenta atrás real hasta ese instante.
 * - Paraguas de racha: SIN fecha de fin. Solo se desarma al liquidar un
 *   día NO perfecto (sobrevive a los perfectos), así que su texto no
 *   anuncia un fin de hoy falso: «Activo hasta el próximo día no perfecto».
 * - Día protegido: vale solo para el día de activación (se consume al
 *   liquidar ese día); si el día guardado es hoy, termina al final de hoy.
 * - Descanso de acampada: reservado para mañana al activarse; mañana es
 *   «Reservado para mañana» y, llegado ese día, activo hasta su final.
 * - Semilla plantada: estado de varios días sin fecha de fin (florece tras
 *   3 días perfectos y un fallo solo reinicia el contador), así que se
 *   anuncia el progreso sin cuenta atrás. Desaparece cuando el repositorio
 *   la cosecha y limpia `seedPlantedEpochDay`.
 *
 * `COMPLETE_TODAY_NO_REWARD` es instantáneo (marca las diarias sin tocar
 * ningún campo de `PlayerEffects`): no deja estado duradero y no lleva aviso.
 */
internal fun buildActiveEffectNotices(
    effects: PlayerEffects,
    nowMs: Long,
): List<ActiveEffectNotice> {
    val today: LocalDate = Instant.ofEpochMilli(nowMs)
        .atZone(ZoneId.systemDefault()).toLocalDate()
    val todayEpochDay = today.toEpochDay()
    val endOfTodayMs = today.plusDays(1)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun timestampNotice(
        name: String,
        untilEpochMs: Long,
        iconRes: Int,
    ): ActiveEffectNotice {
        val remainingMs = untilEpochMs - nowMs
        return ActiveEffectNotice(
            primaryText = "Efecto · $name",
            secondaryText = "Termina en ${effectRemainingFragment(remainingMs)}",
            semanticsDescription = "Efecto $name, termina en ${effectSpokenRemaining(remainingMs)}",
            iconRes = iconRes,
        )
    }

    fun endOfTodayNotice(name: String, iconRes: Int): ActiveEffectNotice {
        val remainingMs = (endOfTodayMs - nowMs).coerceAtLeast(0L)
        val spoken = effectSpokenRemaining(remainingMs)
        val verb = if (spoken.startsWith("menos") || spoken.startsWith("1 ")) {
            "queda"
        } else {
            "quedan"
        }
        return ActiveEffectNotice(
            primaryText = "Efecto · $name",
            secondaryText = "Termina al final de hoy · quedan ${effectRemainingFragment(remainingMs)}",
            semanticsDescription = "Efecto $name, termina al final de hoy, $verb $spoken",
            iconRes = iconRes,
        )
    }

    return buildList {
        effects.xpBoostUntilEpochMs
            ?.takeIf { it > nowMs }
            ?.let { until ->
                add(timestampNotice("Doble XP", until, R.drawable.ic_lucide_coffee))
            }
        effects.coinsBoostUntilEpochMs
            ?.takeIf { it > nowMs }
            ?.let { until ->
                add(
                    timestampNotice(
                        "Doble monedas",
                        until,
                        R.drawable.ic_lucide_circle_dollar_sign,
                    ),
                )
            }
        if (effects.umbrellaArmed) {
            add(
                ActiveEffectNotice(
                    primaryText = "Efecto · Paraguas de racha",
                    secondaryText = "Activo hasta el próximo día no perfecto",
                    semanticsDescription =
                        "Efecto Paraguas de racha, activo hasta el próximo día no perfecto",
                    iconRes = R.drawable.ic_lucide_umbrella,
                ),
            )
        }
        if (effects.protectedEpochDay != null &&
            effects.protectedEpochDay == todayEpochDay
        ) {
            add(endOfTodayNotice("Día protegido", R.drawable.ic_lucide_shield))
        }
        when (effects.campingRestEpochDay) {
            todayEpochDay -> add(
                endOfTodayNotice("Descanso de acampada", R.drawable.ic_lucide_tent),
            )
            todayEpochDay + 1L -> add(
                ActiveEffectNotice(
                    primaryText = "Efecto · Descanso de acampada",
                    secondaryText = "Reservado para mañana",
                    semanticsDescription =
                        "Efecto Descanso de acampada, reservado para mañana",
                    iconRes = R.drawable.ic_lucide_tent,
                ),
            )
        }
        if (effects.seedPlantedEpochDay != null) {
            val perfectDays = effects.seedPerfectDays.coerceIn(0, 3)
            add(
                ActiveEffectNotice(
                    primaryText = "Efecto · Semilla plantada",
                    secondaryText = "$perfectDays/3 días perfectos",
                    semanticsDescription =
                        "Efecto Semilla plantada, $perfectDays de 3 días perfectos",
                    iconRes = R.drawable.ic_lucide_sprout,
                ),
            )
        }
    }
}

/**
 * Fragmento visible de tiempo restante: «3 h 24 min», «1 h 05 min» (con
 * ceros en los minutos cuando hay horas), «24 min» o, si queda menos de
 * un minuto, «menos de 1 min».
 */
private fun effectRemainingFragment(remainingMs: Long): String {
    if (remainingMs < 60_000L) return "menos de 1 min"
    val totalMinutes = remainingMs / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d h %02d min", hours, minutes)
    } else {
        "$minutes min"
    }
}

/** Tiempo restante deletreado para TalkBack: «3 horas 24 minutos», «1 minuto»… */
private fun effectSpokenRemaining(remainingMs: Long): String {
    if (remainingMs < 60_000L) return "menos de un minuto"
    val totalMinutes = remainingMs / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    val hourPart = if (hours > 0L) {
        "$hours ${if (hours == 1L) "hora" else "horas"}"
    } else {
        null
    }
    val minutePart = if (minutes > 0L) {
        "$minutes ${if (minutes == 1L) "minuto" else "minutos"}"
    } else {
        null
    }
    return listOfNotNull(hourPart, minutePart).joinToString(" ")
}

/**
 * Tarjeta oscura a todo ancho de un efecto activo: icono Lucide del efecto
 * y, a su derecha, el titular «Efecto · <Nombre>» con el secundario de
 * duración/estado. La semántica del contenedor anuncia nombre y tiempo
 * restante completos («Efecto Doble XP, termina en 3 horas 24 minutos»).
 */
@Composable
private fun ActiveEffectNoticeCard(notice: ActiveEffectNotice) {
    Surface(
        color = pixelCardElevatedColor(),
        border = BorderStroke(1.dp, pixelBorderColor()),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = notice.semanticsDescription
            },
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(notice.iconRes),
                contentDescription = null,
                tint = PixelColors.AccentText,
                modifier = Modifier.size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = notice.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = notice.secondaryText,
                    fontSize = 14.sp,
                    color = pixelSecondaryText(),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PunishmentCard(
    punishment: PendingPunishment,
    annulButtonLabel: String?,
    sacrificeItemTitle: String?,
    busy: Boolean,
    onComplete: () -> Unit,
    onAnnulWithShield: () -> Unit,
    onAnnulWithSacrifice: () -> Unit = {},
) {
    Surface(
        color = pixelCardColor(),
        border = BorderStroke(1.dp, pixelBorderColor()),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(pixelCardElevatedColor(), RoundedCornerShape(12.dp))
                        .border(1.dp, pixelBorderColor(), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lucide_hourglass),
                        contentDescription = null,
                        tint = PixelColors.TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = punishment.punishmentName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.weight(1f),
                )
            }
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
                    color = pixelCardElevatedColor(),
                    border = pixelSubtleBorder(),
                    shape = RoundedCornerShape(percent = 50),
                ) {
                    Text(
                        text = "A la mitad",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelPrimaryText(),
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
                if (annulButtonLabel != null) {
                    PixelTonalButton(
                        text = annulButtonLabel,
                        onClick = onAnnulWithShield,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(PixelSpacing.ButtonHeight),
                        enabled = !busy,
                        maxLines = 2,
                    )
                }
            }
            if (sacrificeItemTitle != null) {
                PixelTonalButton(
                    text = "Anular con sacrificio",
                    onClick = onAnnulWithSacrifice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.ButtonHeight),
                    enabled = !busy,
                    maxLines = 2,
                )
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
        border = BorderStroke(1.dp, pixelBorderColor()),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(pixelCardElevatedColor(), RoundedCornerShape(12.dp))
                        .border(1.dp, pixelBorderColor(), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lucide_heart_filled),
                        contentDescription = null,
                        tint = PixelColors.Danger,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = resurrection.name,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.weight(1f),
                )
            }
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

/**
 * Cabecera de sección de misiones («Diarias»/«Semanales»/«Mensuales») con
 * su contador `hechas/total` a la derecha, con el mismo estilo tipográfico
 * que la etiqueta. El texto visible es exactamente `N/M` (también `0/0`
 * sin misiones en la sección) y la semántica completa es
 * «<sección>: N de M completadas». Sin contadores (null) es la cabecera
 * sencilla de «Castigos pendientes», como antes.
 */
@Composable
private fun SectionHeader(
    label: String,
    completedCount: Int? = null,
    totalCount: Int? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = pixelSecondaryText(),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(pixelBorderColor()),
        )
        if (completedCount != null && totalCount != null) {
            Text(
                text = "$completedCount/$totalCount",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = pixelSecondaryText(),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.semantics {
                    contentDescription = "$label: $completedCount de $totalCount completadas"
                },
            )
        }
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
    sacrificeItemTitle: String? = null,
    onSacrifice: () -> Unit = {},
    // Bloqueo por castigo pendiente: deshabilita las acciones que avanzan la
    // misión (completar, +1, iniciar temporizador, salud y sacrificio) y
    // muestra la marca de candado. «Cancelar temporizador» NO se bloquea:
    // cancelar no completa nada y deja la sesión sin estado zombi; el
    // completado automático por fin de temporizador/Health no pasa por esta
    // UI (es del servicio/repositorio, sin tocar aquí).
    blockedByPunishment: Boolean = false,
) {
    val mission = progress.mission
    val completed = progress.completed
    val remaining = (mission.targetQty - progress.currentQty).coerceAtLeast(0)
    val actionsEnabled = !busy && !blockedByPunishment
    Surface(
        color = pixelCardColor(),
        border = BorderStroke(1.dp, pixelBorderColor()),
        shape = RoundedCornerShape(16.dp),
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
                // Loseta inicial de la fila: el icono propio de la misión
                // (el elegido al crearla). Pendiente: loseta neutra con el
                // icono en tint del tema. Completada: el MISMO icono propio
                // en blanco sobre la loseta oscura, con borde `Success` y
                // resplandor suave verde (halo translúcido + sombra
                // tintada, el patrón de las losetas de rareza de tienda).
                // La píldora «Hecha» y los textos «Completada…» de la fila
                // se conservan (nunca solo color). Ambos iconos son
                // decorativos: la semántica de la fila completada sigue
                // siendo su texto completo.
                if (completed) {
                    val tileShape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    PixelColors.Success.copy(alpha = 0.20f),
                                    RoundedCornerShape(16.dp),
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(4.dp)
                                .background(
                                    PixelColors.Success.copy(alpha = 0.28f),
                                    tileShape,
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = tileShape,
                                    ambientColor = PixelColors.Success,
                                    spotColor = PixelColors.Success,
                                )
                                .background(pixelCardElevatedColor(), tileShape)
                                .border(1.5.dp, PixelColors.Success, tileShape)
                                .padding(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            PixelMissionIcon(
                                iconKey = mission.iconKey,
                                modifier = Modifier.fillMaxSize(),
                                tint = PixelColors.CardWhite,
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(pixelCardElevatedColor(), RoundedCornerShape(12.dp))
                            .border(1.dp, pixelBorderColor(), RoundedCornerShape(12.dp))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        PixelMissionIcon(
                            iconKey = mission.iconKey,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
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
                                color = PixelColors.Success,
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
                                        color = PixelColors.CardWhite,
                                    )
                                    Text(
                                        text = "Hecha",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PixelColors.CardWhite,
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

                // Acción a la derecha según el tipo de verificación (los
                // mismos botones, textos y estados de habilitación de
                // siempre, ahora en columna junto al título). En una fila
                // completada no hay columna de botones: quedan la píldora
                // «Hecha», los textos de cobro y la barra verde.
                if (!completed) {
                when (mission.verifyType) {
                    VerifyType.MANUAL -> {
                        Column(
                            modifier = Modifier.width(104.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Sin alto fijo: el kit impone mínimo 48 dp y
                            // la etiqueta puede envolver a dos líneas (p. ej.
                            // con font_scale 1.3 «Completar» no cabe en una
                            // sola en los 104 dp de la columna); con alto
                            // fijo de 48 dp y maxLines=1 se truncaba.
                            PixelActionButton(
                                text = "Completar",
                                onClick = onComplete,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = actionsEnabled,
                                maxLines = 2,
                            )
                            PixelTonalButton(
                                text = "+1",
                                onClick = onAddOne,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PixelSpacing.ButtonHeight),
                                enabled = actionsEnabled,
                            )
                        }
                    }

                    VerifyType.TIMER -> {
                        val session = runningSession
                            if (session == null) {
                                // Sin alto fijo: el kit impone mínimo 48 dp y
                                // la etiqueta a dos líneas crece sin recortarse.
                                PixelActionButton(
                                    text = "Iniciar temporizador (${mission.timerMinutes} min)",
                                    onClick = onStartTimer,
                                    modifier = Modifier.width(150.dp),
                                    enabled = actionsEnabled,
                                    maxLines = 3,
                                    fontSize = 14.sp,
                                )
                            } else {
                                PixelPrimaryButton(
                                    text = "Cancelar temporizador",
                                    onClick = { onCancelTimer(session) },
                                    modifier = Modifier.width(150.dp),
                                    enabled = !busy,
                                    maxLines = 3,
                                    fontSize = 14.sp,
                                )
                            }
                    }

                    VerifyType.HEALTH_CONNECT -> {
                        Column(
                            modifier = Modifier.width(120.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Sin alto fijo (mismo motivo que «Completar»:
                            // con font_scale grande «Actualizar» envolverá
                            // a dos líneas en vez de truncarse; a ×1.0 el
                            // alto sigue siendo el mínimo de 48 dp del kit).
                            PixelTonalButton(
                                text = "Actualizar",
                                onClick = onRefreshHealth,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = actionsEnabled,
                                maxLines = 2,
                            )
                            if (healthSdkAvailable && !healthGranted) {
                                PixelActionButton(
                                    text = "Conceder permiso",
                                    onClick = onRequestHealthPermission,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = actionsEnabled,
                                    maxLines = 2,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                }
                }
            }

            PixelProgressBar(
                currentQty = progress.currentQty,
                targetQty = mission.targetQty,
                completed = completed,
            )

            // Marca visible del bloqueo por castigo pendiente (solo en
            // tarjetas con acciones: una completada no tiene nada que bloquear).
            if (blockedByPunishment && !completed) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PixelLockIcon(modifier = Modifier.size(16.dp))
                    Text(
                        text = "Bloqueado por el castigo pendiente",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = pixelErrorText(),
                    )
                }
            }

            if (completed) {
                Text(
                    text = "Ya has cobrado la recompensa de este periodo.",
                    fontSize = 14.sp,
                    color = pixelGreenText(),
                )
            }
            if (mission.verifyType == VerifyType.TIMER && !completed) {
                val session = runningSession
                if (session != null) {
                    TimerCountdownText(endsAtEpochMs = session.endsAtEpochMs)
                }
            }
            if (mission.verifyType == VerifyType.HEALTH_CONNECT) {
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
            }
            // Sacrificio (BD v10): solo con un objeto SACRIFICE_LIFE en el
            // inventario y en misiones pendientes; abre la confirmación con
            // el coste visible (−1 vida) en la pantalla de Inicio.
            if (!completed && sacrificeItemTitle != null) {
                PixelTonalButton(
                    text = "Completar con sacrificio",
                    onClick = onSacrifice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.ButtonHeight),
                    enabled = actionsEnabled,
                    maxLines = 2,
                )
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
    // Bloqueo por castigo pendiente: el botón de crear misión queda
    // deshabilitado igual que el «+ Nueva misión» de la cabecera.
    createEnabled: Boolean = true,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(pixelCardElevatedColor(), RoundedCornerShape(16.dp))
                .border(1.dp, pixelBorderColor(), RoundedCornerShape(16.dp))
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            PixelMissionIcon(
                iconKey = "star",
                modifier = Modifier.fillMaxSize(),
            )
        }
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
            enabled = createEnabled,
        )
    }
}
