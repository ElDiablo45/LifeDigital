package com.dblife.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.RectangleShape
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.MissionProgress
import com.dblife.app.domain.PendingPunishment
import com.dblife.app.domain.Player
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.ShopCatalog
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.dblife.app.ui.components.PixelBackground
import com.dblife.app.ui.components.PixelCoin
import com.dblife.app.ui.components.PixelHearts
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.components.PixelProgressBar
import com.dblife.app.ui.components.Scene3DCharacter
import com.dblife.app.ui.theme.PixelColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pantalla de Inicio (Fase 1): escena de pueblo/granja con el personaje
 * principal 3D (gesto según evento y vidas; el muñeco pixel queda como
 * reserva mientras carga y en los tests), cabecera con corazones,
 * monedas, nivel y racha, y misiones del periodo agrupadas por frecuencia.
 */
@Composable
fun HomeScreen(
    repository: GameRepository,
    onOpenConfig: () -> Unit = {},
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
    val shieldQty = inventory.firstOrNull { it.itemKey == ShopCatalog.SHIELD }?.quantity ?: 0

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

    // Personaje principal 3D: gesto transitorio por evento de juego (sin
    // bucle). Mientras hay uno activo manda sobre el estado base; al cabo de
    // su duración se vuelve al estado base según las vidas actuales. Cada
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
            rewardCoins = rewardCoins,
            rewardKey = rewardKey,
            onRewardAnimationFinished = { rewardCoins = null },
            modifier = Modifier
                .fillMaxWidth()
                .height(292.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                shape = RectangleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.GreenAction,
                    contentColor = PixelColors.Cream,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(text = "+ Nueva misión", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Configuración se abre desde Inicio (sin 4ª pestaña) y está siempre visible.
        Button(
            onClick = onOpenConfig,
            shape = RectangleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = PixelColors.WoodMid,
                contentColor = PixelColors.Cream,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .height(48.dp),
        ) {
            Text(text = "Configuración", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }

        if (errorMessage != null) {
            Surface(
                color = PixelColors.Cream,
                border = BorderStroke(2.dp, PixelColors.ErrorRed),
                shape = RectangleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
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
                shape = RectangleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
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
                    start = 12.dp,
                    end = 12.dp,
                    bottom = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                busy = pendingMissionId != null,
                                onAddOne = { addProgress(progress.mission.id, 1) },
                                onComplete = {
                                    val remaining =
                                        (progress.mission.targetQty - progress.currentQty)
                                            .coerceAtLeast(0)
                                    if (remaining > 0) {
                                        addProgress(progress.mission.id, remaining)
                                    }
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
            onCreate = { name, iconKey, frequency, targetQty, punishmentId ->
                repository.createMission(name, iconKey, frequency, targetQty, punishmentId)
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
        color = PixelColors.CardBg,
        border = BorderStroke(3.dp, PixelColors.ErrorRed),
        shape = RectangleShape,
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onComplete,
                    enabled = !busy,
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.GreenAction,
                        contentColor = PixelColors.Cream,
                        disabledContainerColor = PixelColors.DisabledBg,
                        disabledContentColor = PixelColors.DisabledInk,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(text = "Cumplido", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (showShieldButton) {
                    Button(
                        onClick = onAnnulWithShield,
                        enabled = !busy,
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixelColors.GoldAction,
                            contentColor = PixelColors.Ink,
                            disabledContainerColor = PixelColors.DisabledBg,
                            disabledContentColor = PixelColors.DisabledInk,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp),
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
        color = PixelColors.Cream,
        border = BorderStroke(3.dp, PixelColors.WoodDark),
        shape = RectangleShape,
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
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.WoodMid,
                        contentColor = PixelColors.Cream,
                        disabledContainerColor = PixelColors.DisabledBg,
                        disabledContentColor = PixelColors.DisabledInk,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(text = "+1", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onComplete,
                    enabled = !busy,
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.GoldAction,
                        contentColor = PixelColors.Ink,
                        disabledContainerColor = PixelColors.DisabledBg,
                        disabledContentColor = PixelColors.DisabledInk,
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(46.dp),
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
    rewardCoins: Int?,
    rewardKey: Int,
    onRewardAnimationFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val sceneWidth = maxWidth
        val sceneHeight = maxHeight

        PixelBackground(modifier = Modifier.fillMaxSize())

        // Personaje principal 3D en el mismo hueco que ocupaba el muñeco
        // pixel (centrado abajo). El pixel queda como reserva dentro de
        // Scene3DCharacter: mientras carga el modelo y en Robolectric, donde
        // recibe las mismas vidas/celebración de siempre.
        Scene3DCharacter(
            animationName = characterAnimationName,
            animationLoop = characterAnimationLoop,
            fallbackLives = player.lives,
            fallbackCelebrateKey = celebrateKey,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(112.dp)
                .height(168.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = PixelColors.CardBg,
                    border = BorderStroke(2.dp, PixelColors.WoodDark),
                    shape = RectangleShape,
                    modifier = Modifier.semantics {
                        contentDescription = "Vidas: ${player.lives} de ${GameConfig.maxLives}"
                    },
                ) {
                    PixelHearts(
                        lives = player.lives,
                        maxLives = GameConfig.maxLives,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                CoinCounter(coins = player.coins)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatChip(text = "Nivel ${player.level}")
                StatChip(
                    text = if (player.streakDays == 1) {
                        "Racha: 1 día"
                    } else {
                        "Racha: ${player.streakDays} días"
                    },
                )
            }
        }

        // Monedas + texto «+N» que vuelan del muñeco al contador de monedas.
        val flyingCoins = rewardCoins
        if (flyingCoins != null && flyingCoins > 0) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(rewardKey) {
                progress.snapTo(0f)
                progress.animateTo(1f, animationSpec = tween(durationMillis = 1150))
                onRewardAnimationFinished()
            }
            val t = progress.value
            val startX = sceneWidth * 0.50f - 11.dp
            val startY = sceneHeight * 0.62f
            val endX = sceneWidth - 74.dp
            val endY = 14.dp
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
        color = PixelColors.CardBg,
        border = BorderStroke(2.dp, PixelColors.WoodDark),
        shape = RectangleShape,
        modifier = Modifier.semantics {
            contentDescription = "Monedas: $coins"
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PixelCoin(modifier = Modifier.size(22.dp))
            Text(
                text = coins.toString(),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
            )
        }
    }
}

@Composable
private fun StatChip(text: String) {
    Surface(
        color = PixelColors.CardBg,
        border = BorderStroke(2.dp, PixelColors.WoodDark),
        shape = RectangleShape,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = PixelColors.Ink,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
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
                .height(3.dp)
                .background(PixelColors.WoodLight),
        )
    }
}

@Composable
private fun MissionCard(
    progress: MissionProgress,
    busy: Boolean,
    onAddOne: () -> Unit,
    onComplete: () -> Unit,
) {
    val mission = progress.mission
    val completed = progress.completed
    val remaining = (mission.targetQty - progress.currentQty).coerceAtLeast(0)
    Surface(
        color = if (completed) Color(0xFFEAF5D6) else PixelColors.CardBg,
        border = BorderStroke(
            width = 3.dp,
            color = if (completed) PixelColors.GreenDark else PixelColors.WoodDark,
        ),
        shape = RectangleShape,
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
                        .background(PixelColors.Cream)
                        .border(2.dp, PixelColors.WoodMid)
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
                                shape = RectangleShape,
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAddOne,
                        enabled = !busy && !completed,
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixelColors.WoodMid,
                            contentColor = PixelColors.Cream,
                            disabledContainerColor = PixelColors.DisabledBg,
                            disabledContentColor = PixelColors.DisabledInk,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(text = "+1", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onComplete,
                        enabled = !busy && !completed,
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PixelColors.GoldAction,
                            contentColor = PixelColors.Ink,
                            disabledContainerColor = PixelColors.DisabledBg,
                            disabledContentColor = PixelColors.DisabledInk,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(text = "Completar", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
            }
        }
    }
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
            shape = RectangleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = PixelColors.GreenAction,
                contentColor = PixelColors.Cream,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Crear mi primera misión",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
