package com.dblife.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.R
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.Player
import com.dblife.app.domain.VerifyType
import com.dblife.app.ui.components.PixelActionButton
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.components.PixelTonalButton
import com.dblife.app.ui.components.nextWeekdayNameInSpanish
import com.dblife.app.ui.components.weekdayNameInSpanish
import com.dblife.app.ui.components.pixelBorderColor
import com.dblife.app.ui.components.pixelCardColor
import com.dblife.app.ui.components.pixelCardElevatedColor
import com.dblife.app.ui.components.pixelDisabledContainer
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelPrimaryColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelSurfaceVariantColor
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Asistente de configuración inicial (primera ejecución, 7 pantallas):
 * bienvenida (sin numerar) y seis pasos numerados —1 nombre, 2
 * notificaciones, 3 misiones, 4 castigos, 5 caprichos y 6 resumen— con
 * barra fina de progreso y texto «Paso N de 6». Cada paso guarda al
 * momento vía repositorio (modo inicial libre mientras
 * `setupCompleted == false`): el nombre con [GameRepository.setPlayerDisplayName],
 * el recordatorio opcional con [GameRepository.addReminder], y plantillas
 * y formularios propios con los métodos de creación existentes. Continuar
 * exige el mínimo de cada paso (nombre no vacío y ≥1 misión, castigo y
 * capricho; los conteos salen de los flows del repositorio). Al terminar,
 * «Empezar» llama a [GameRepository.completeInitialSetup] y avisa con
 * [onFinished] para que el shell entre en Inicio.
 *
 * Las plantillas marcables guardan la sesión en mapas clave→id: al
 * desmarcar solo se borra lo creado desde la plantilla en esta sesión del
 * asistente; si el elemento ya existía al reanudar (o el borrado quedara
 * programado), se deselecciona sin borrar y se avisa con un texto visible.
 * El paso actual vive en `rememberSaveable`, así que cerrar la app a mitad
 * retoma el asistente donde iba y lo ya guardado persiste en el repo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    repository: GameRepository,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val player by repository.player.collectAsStateWithLifecycle(
        initialValue = Player(
            coins = 0, xp = 0, level = 1, lives = GameConfig.maxLives, streakDays = 0,
        ),
    )
    val missions by repository.missions.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val punishmentDefs by repository.punishmentDefs.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )
    val blackItemDefs by repository.blackItemDefs.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )

    // Paso 6 (resumen): «Tu día de edición» se siembra desde el repo al
    // entrar (en primer arranque el repo emite 1 = lunes) y el usuario lo
    // puede cambiar antes de terminar; se guarda en `finishOnboarding`.
    var editWeekdayChoice by rememberSaveable { mutableIntStateOf(1) }
    var editWeekdayChoiceDirty by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!editWeekdayChoiceDirty) {
            try {
                val guardado = repository.editWeekday.first().coerceIn(1, 7)
                // Recomprobar tras el await: si el usuario ya tocó un chip
                // mientras se leía, no pisar su elección.
                if (!editWeekdayChoiceDirty) editWeekdayChoice = guardado
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sin lectura fiable se queda el defecto (lunes).
            }
        }
    }
    val editWeekdayChoiceName = weekdayNameInSpanish(editWeekdayChoice)
    val nextEditWeekdayChoiceName = nextWeekdayNameInSpanish(editWeekdayChoice)

    var step by rememberSaveable { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showNewMission by rememberSaveable { mutableStateOf(false) }

    // Paso 2 (nombre): el texto se siembra desde el repo si ya se había
    // guardado en una visita anterior y el usuario aún no ha tecleado.
    var name by rememberSaveable { mutableStateOf("") }
    var nameDirty by rememberSaveable { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(player.displayName) {
        if (!nameDirty && player.displayName.isNotBlank()) {
            name = player.displayName.trim()
        }
    }

    // Paso 3 (notificaciones): estado honesto del permiso — se inicializa
    // desde el permiso real ya concedido (M6), «omitidas» si nunca se
    // pulsó el botón ni estaba concedido — y recordatorio opcional. La
    // hora ya creada se guarda aparte (`createdReminderMinutes`, -1 =
    // ninguna) para avisar si el usuario la edita después (M3) y para no
    // duplicar el general tras una muerte de proceso (M2).
    var notifStatus by rememberSaveable {
        mutableStateOf(
            if (hasNotificationsPermission(context.applicationContext)) {
                NOTIF_GRANTED
            } else {
                NOTIF_OMITTED
            },
        )
    }
    var notifInfo by remember { mutableStateOf<String?>(null) }
    var reminderOn by rememberSaveable { mutableStateOf(false) }
    var reminderTimeText by rememberSaveable { mutableStateOf("09:00") }
    var reminderCreated by rememberSaveable { mutableStateOf(false) }
    var createdReminderMinutes by rememberSaveable { mutableIntStateOf(-1) }
    var timeError by remember { mutableStateOf<String?>(null) }

    // Sesión de plantillas: claves marcadas e ids creados desde plantilla
    // en esta visita del asistente (solo esos se borran al desmarcar).
    var selectedMissionKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var createdMissionIds by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var selectedPunishmentKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var createdPunishmentIds by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var selectedTreatKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var createdTreatIds by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }

    // Formularios propios de castigos y caprichos.
    var customPunishmentName by rememberSaveable { mutableStateOf("") }
    var customTreatName by rememberSaveable { mutableStateOf("") }
    var customTreatPriceText by rememberSaveable { mutableStateOf("") }
    var customTreatLimitName by rememberSaveable {
        mutableStateOf(BlackLimitType.WEEKLY.name)
    }
    val customTreatLimit = if (customTreatLimitName == BlackLimitType.MONTHLY.name) {
        BlackLimitType.MONTHLY
    } else {
        BlackLimitType.WEEKLY
    }
    val customTreatPrice = customTreatPriceText.trim().toIntOrNull()
    val customTreatPriceValid = customTreatPrice != null && customTreatPrice >= 1

    // Al cambiar de paso se limpian los avisos del paso anterior. Al
    // entrar en Notificaciones (paso 2) se re-seembra el estado desde la
    // realidad, porque el `rememberSaveable` de la sesión puede haberse
    // perdido por muerte de proceso: si el permiso ya está concedido el
    // resumen dirá «activadas» (M6) y, si ya existe un recordatorio
    // general en BD, se marca creado con su hora real y el toggle
    // activado para no crear un segundo general (M2).
    LaunchedEffect(step) {
        errorMessage = null
        infoMessage = null
        if (step == 2) {
            if (hasNotificationsPermission(context.applicationContext) &&
                notifStatus != NOTIF_GRANTED
            ) {
                notifStatus = NOTIF_GRANTED
                notifInfo = "Notificaciones activadas."
            }
            try {
                val general = repository.reminders.first()
                    .firstOrNull { it.missionId == null }
                if (general != null) {
                    reminderCreated = true
                    createdReminderMinutes = general.timeMinutesOfDay
                    reminderTimeText = formatReminderMinutes(general.timeMinutesOfDay)
                    reminderOn = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sin lectura fiable no se siembra nada: al continuar se
                // vuelve a leer antes de crear (ver continueNotifications).
            }
        }
    }

    fun showRepoError(e: Exception, fallback: String) {
        errorMessage = e.message?.takeIf { it.isNotBlank() } ?: fallback
        infoMessage = null
    }

    // --- Paso 2: nombre -------------------------------------------------
    fun continueName() {
        if (pending) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            nameError = "Escribe tu nombre para continuar."
            return
        }
        pending = true
        nameError = null
        errorMessage = null
        scope.launch {
            try {
                repository.setPlayerDisplayName(cleanName)
                name = cleanName
                nameDirty = true
                step = 2
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // IllegalArgumentException del repo mostrada tal cual.
                nameError = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo guardar el nombre. Inténtalo de nuevo."
            } finally {
                pending = false
            }
        }
    }

    // --- Paso 3: notificaciones -----------------------------------------
    val ensureNotificationsPermission = rememberEnsureNotificationsPermission()
    fun requestNotifications() {
        if (pending) return
        ensureNotificationsPermission {
            // Al volver del diálogo (o al instante si ya estaba concedido
            // o no hace falta en esta versión) se lee el estado real.
            val granted = hasNotificationsPermission(context.applicationContext)
            notifStatus = if (granted) NOTIF_GRANTED else NOTIF_DENIED
            notifInfo = if (granted) {
                "Notificaciones activadas."
            } else {
                "Puedes activarlas luego en los ajustes del sistema."
            }
        }
    }

    fun continueNotifications() {
        if (pending) return
        if (!reminderOn || reminderCreated) {
            step = 3
            return
        }
        val minutes = parseReminderMinutes(reminderTimeText)
        if (minutes == null) {
            timeError = "Escribe la hora en formato HH:mm (por ejemplo, 09:00)."
            return
        }
        pending = true
        errorMessage = null
        scope.launch {
            try {
                // M2, segunda barrera: releer BD justo antes de crear. Si
                // ya existe un general (creado en otra vida del proceso),
                // se adopta su hora y nunca se llama a addReminder dos
                // veces para el general desde el asistente.
                val existingGeneral = repository.reminders.first()
                    .firstOrNull { it.missionId == null }
                if (existingGeneral != null) {
                    reminderCreated = true
                    createdReminderMinutes = existingGeneral.timeMinutesOfDay
                    reminderTimeText = formatReminderMinutes(existingGeneral.timeMinutesOfDay)
                    reminderOn = true
                } else {
                    repository.addReminder(missionId = null, timeMinutesOfDay = minutes)
                    reminderCreated = true
                    createdReminderMinutes = minutes
                }
                step = 3
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, "No se pudo crear el recordatorio diario.")
            } finally {
                pending = false
            }
        }
    }

    // --- Paso 4: plantillas de misión ------------------------------------
    fun toggleMissionTemplate(template: MissionTemplate) {
        if (pending) return
        val key = template.key
        val wasSelected = key in selectedMissionKeys
        pending = true
        errorMessage = null
        scope.launch {
            try {
                if (!wasSelected) {
                    // Reanudación: si ya existe una misión con ese nombre
                    // (creada en una visita anterior), se marca sin duplicar.
                    // Se relee el flow en la corrutina, no el snapshot de
                    // composición, para no decidir con datos viejos (M5).
                    val existing = repository.missions.first()
                        .firstOrNull { it.mission.name == template.name }
                    if (existing != null) {
                        selectedMissionKeys = selectedMissionKeys + key
                        infoMessage = null
                    } else {
                        val result = repository.createMission(
                            name = template.name,
                            iconKey = template.iconKey,
                            frequency = template.frequency,
                            targetQty = template.targetQty,
                            verifyType = template.verifyType,
                            timerMinutes = template.timerMinutes,
                            healthKind = template.healthKind,
                        )
                        val newId = result.missionId
                        if (newId != null && !result.scheduledTuesday) {
                            createdMissionIds = createdMissionIds + (key to newId)
                            selectedMissionKeys = selectedMissionKeys + key
                            infoMessage = null
                        } else {
                            infoMessage =
                                "Misión programada: se aplicará el $nextEditWeekdayChoiceName."
                        }
                    }
                } else {
                    val createdId = createdMissionIds[key]
                    if (createdId != null) {
                        val scheduling = repository.deleteMission(createdId)
                        createdMissionIds = createdMissionIds - key
                        infoMessage = if (scheduling == ChangeScheduling.SCHEDULED_TUESDAY) {
                            "La misión seguirá en tu lista: " +
                                "el borrado se aplicará el $nextEditWeekdayChoiceName."
                        } else {
                            null
                        }
                    } else {
                        infoMessage =
                            "La misión seguirá en tu lista: " +
                                "no se creó desde una plantilla en esta sesión."
                    }
                    selectedMissionKeys = selectedMissionKeys - key
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, "No se pudo guardar la misión.")
            } finally {
                pending = false
            }
        }
    }

    // --- Paso 5: sugerencias de castigo ----------------------------------
    fun togglePunishmentSuggestion(suggestion: PunishmentSuggestion) {
        if (pending) return
        val key = suggestion.key
        val wasSelected = key in selectedPunishmentKeys
        pending = true
        errorMessage = null
        scope.launch {
            try {
                if (!wasSelected) {
                    // M5: releer el flow real del repo (`punishmentDefs`)
                    // dentro de la corrutina en vez del snapshot.
                    val existing = repository.punishmentDefs.first()
                        .firstOrNull { it.name == suggestion.name }
                    if (existing != null) {
                        selectedPunishmentKeys = selectedPunishmentKeys + key
                        infoMessage = null
                    } else {
                        val newId = repository.addPunishment(suggestion.name)
                        if (newId == -1L) {
                            infoMessage = "Castigo programado: se aplicará el $nextEditWeekdayChoiceName."
                        } else {
                            createdPunishmentIds = createdPunishmentIds + (key to newId)
                            selectedPunishmentKeys = selectedPunishmentKeys + key
                            infoMessage = null
                        }
                    }
                } else {
                    val createdId = createdPunishmentIds[key]
                    if (createdId != null) {
                        val scheduling = repository.deletePunishment(createdId)
                        createdPunishmentIds = createdPunishmentIds - key
                        infoMessage = if (scheduling == ChangeScheduling.SCHEDULED_TUESDAY) {
                            "El castigo seguirá en tu lista: " +
                                "el borrado se aplicará el $nextEditWeekdayChoiceName."
                        } else {
                            null
                        }
                    } else {
                        infoMessage =
                            "El castigo seguirá en tu lista: " +
                                "no se creó desde una sugerencia en esta sesión."
                    }
                    selectedPunishmentKeys = selectedPunishmentKeys - key
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, "No se pudo guardar el castigo.")
            } finally {
                pending = false
            }
        }
    }

    fun addCustomPunishment() {
        val cleanName = customPunishmentName.trim()
        if (pending || cleanName.isEmpty()) return
        pending = true
        errorMessage = null
        scope.launch {
            try {
                val newId = repository.addPunishment(cleanName)
                if (newId == -1L) {
                    infoMessage = "Castigo programado: se aplicará el $nextEditWeekdayChoiceName."
                } else {
                    customPunishmentName = ""
                    infoMessage = "Castigo añadido."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, "No se pudo añadir el castigo.")
            } finally {
                pending = false
            }
        }
    }

    // --- Paso 6: sugerencias y formulario de caprichos -------------------
    fun toggleTreatSuggestion(suggestion: TreatSuggestion) {
        if (pending) return
        val key = suggestion.key
        val wasSelected = key in selectedTreatKeys
        pending = true
        errorMessage = null
        scope.launch {
            try {
                if (!wasSelected) {
                    // M5: releer el flow real del repo (`blackItemDefs`)
                    // dentro de la corrutina en vez del snapshot.
                    val existing = repository.blackItemDefs.first()
                        .firstOrNull { it.name == suggestion.name }
                    if (existing != null) {
                        selectedTreatKeys = selectedTreatKeys + key
                        infoMessage = null
                    } else {
                        val newId = repository.addBlackItem(
                            name = suggestion.name,
                            iconKey = suggestion.iconKey,
                            priceCoins = 50,
                            limitType = BlackLimitType.WEEKLY,
                        )
                        if (newId == -1L) {
                            infoMessage = "Capricho programado: se aplicará el $nextEditWeekdayChoiceName."
                        } else {
                            createdTreatIds = createdTreatIds + (key to newId)
                            selectedTreatKeys = selectedTreatKeys + key
                            infoMessage = null
                        }
                    }
                } else {
                    val createdId = createdTreatIds[key]
                    if (createdId != null) {
                        val scheduling = repository.deleteBlackItem(createdId)
                        createdTreatIds = createdTreatIds - key
                        infoMessage = if (scheduling == ChangeScheduling.SCHEDULED_TUESDAY) {
                            "El capricho seguirá en tu lista: " +
                                "el borrado se aplicará el $nextEditWeekdayChoiceName."
                        } else {
                            null
                        }
                    } else {
                        infoMessage =
                            "El capricho seguirá en tu lista: " +
                                "no se creó desde una sugerencia en esta sesión."
                    }
                    selectedTreatKeys = selectedTreatKeys - key
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, "No se pudo guardar el capricho.")
            } finally {
                pending = false
            }
        }
    }

    fun addCustomTreat() {
        val cleanName = customTreatName.trim()
        val price = customTreatPrice
        if (pending || cleanName.isEmpty() || price == null || price < 1) return
        pending = true
        errorMessage = null
        scope.launch {
            try {
                val newId = repository.addBlackItem(
                    name = cleanName,
                    iconKey = "star",
                    priceCoins = price,
                    limitType = customTreatLimit,
                )
                if (newId == -1L) {
                    infoMessage = "Capricho programado: se aplicará el $nextEditWeekdayChoiceName."
                } else {
                    customTreatName = ""
                    customTreatPriceText = ""
                    customTreatLimitName = BlackLimitType.WEEKLY.name
                    infoMessage = "Capricho añadido."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, "No se pudo añadir el capricho.")
            } finally {
                pending = false
            }
        }
    }

    // --- Paso 7: resumen y cierre ----------------------------------------
    fun finishOnboarding() {
        if (pending) return
        pending = true
        errorMessage = null
        scope.launch {
            try {
                // El día elegido se guarda ANTES de terminar el setup: si
                // falla, se muestra el error y no se termina el asistente.
                repository.setEditWeekday(editWeekdayChoice)
                repository.completeInitialSetup()
                onFinished()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showRepoError(e, "No se pudo terminar la configuración inicial.")
            } finally {
                pending = false
            }
        }
    }

    // M7: además del botón deshabilitado, la acción primaria revalida el
    // mínimo de su paso contra el estado actual antes de avanzar; si no
    // se cumple se queda en el paso mostrando el contador actual (texto
    // ya existente del propio paso) en el aviso de error.
    fun primaryAction() {
        when (step) {
            0 -> step = 1
            1 -> continueName()
            2 -> continueNotifications()
            3 -> if (missions.isNotEmpty()) {
                step++
            } else {
                errorMessage = missionCountLabel(missions.size)
            }
            4 -> if (punishmentDefs.isNotEmpty()) {
                step++
            } else {
                errorMessage = punishmentCountLabel(punishmentDefs.size)
            }
            5 -> if (blackItemDefs.isNotEmpty()) {
                step++
            } else {
                errorMessage = treatCountLabel(blackItemDefs.size)
            }
            else -> when {
                missions.isEmpty() ->
                    errorMessage = missionCountLabel(missions.size)
                punishmentDefs.isEmpty() ->
                    errorMessage = punishmentCountLabel(punishmentDefs.size)
                blackItemDefs.isEmpty() ->
                    errorMessage = treatCountLabel(blackItemDefs.size)
                else -> finishOnboarding()
            }
        }
    }

    // El Atrás del sistema retrocede de paso; en el primero, por defecto
    // (sale de la app), como hacen el resto de pantallas sin BackHandler.
    BackHandler(enabled = step > 0) {
        if (!pending) step--
    }

    val primaryText = if (step == 0 || step == 6) "Empezar" else "Continuar"
    val primaryEnabled = when (step) {
        1 -> name.isNotBlank() && !pending
        3 -> missions.isNotEmpty() && !pending
        4 -> punishmentDefs.isNotEmpty() && !pending
        5 -> blackItemDefs.isNotEmpty() && !pending
        else -> !pending
    }
    val summaryName = player.displayName.trim().ifBlank { name.trim() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = PixelSpacing.ScreenMargin),
        ) {
            // Cabecera de progreso: barra fina + «Paso N de 6» (la
            // bienvenida no cuenta como paso numerado).
            Column(
                modifier = Modifier.padding(top = PixelSpacing.StepLarge, bottom = PixelSpacing.StepMedium),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(pixelCardElevatedColor(), RoundedCornerShape(percent = 50)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = step / 6f)
                            .height(4.dp)
                            .background(PixelColors.Accent, RoundedCornerShape(percent = 50)),
                    )
                }
                if (step > 0) {
                    Text(
                        text = "Paso $step de 6",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pixelSecondaryText(),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
            ) {
                when (step) {
                    0 -> {
                        Text(
                            text = "Bienvenido a dbLife",
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Tu pueblo te espera: crea tus hábitos, " +
                                "cúmplelos y haz crecer tu vida en el juego.",
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            color = pixelSecondaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        welcomeLines.forEach { (iconRes, text) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(pixelCardElevatedColor(), RoundedCornerShape(12.dp))
                                        .border(1.dp, pixelBorderColor(), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(iconRes),
                                        contentDescription = null,
                                        tint = pixelPrimaryText(),
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Text(
                                    text = text,
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                    color = pixelPrimaryText(),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    1 -> {
                        Text(
                            text = "¿Cómo quieres que te llamemos?",
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Lo verás en tu saludo de Inicio y en tu Perfil.",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelSecondaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { newText ->
                                if (newText.length <= 24) {
                                    name = newText
                                    nameDirty = true
                                    nameError = null
                                }
                            },
                            label = { Text(text = "Tu nombre", fontSize = 14.sp) },
                            placeholder = { Text(text = "Ej.: Alex", fontSize = 14.sp) },
                            singleLine = true,
                            enabled = !pending,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { continueName() }),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = pixelPrimaryColor(),
                                unfocusedBorderColor = pixelBorderColor(),
                                focusedContainerColor = pixelCardColor(),
                                unfocusedContainerColor = pixelCardColor(),
                                disabledContainerColor = pixelDisabledContainer(),
                                cursorColor = pixelPrimaryColor(),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PixelSpacing.FieldHeight),
                        )
                        if (nameError != null) {
                            Text(
                                text = nameError.orEmpty(),
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                color = pixelErrorText(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    2 -> {
                        Text(
                            text = "Notificaciones",
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Recibirás recordatorios de tus misiones, un aviso cuando " +
                                "termine el temporizador y avisos de castigos a punto de vencer.",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelSecondaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        PixelActionButton(
                            text = "Activar notificaciones",
                            onClick = { requestNotifications() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PixelSpacing.ButtonHeight),
                            enabled = !pending,
                        )
                        if (notifInfo != null) {
                            Text(
                                text = notifInfo.orEmpty(),
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                color = if (notifStatus == NOTIF_GRANTED) {
                                    pixelGreenText()
                                } else {
                                    pixelSecondaryText()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (notifStatus == NOTIF_OMITTED) {
                            Text(
                                text = "Si no las activas ahora, siempre podrás hacerlo " +
                                    "luego en los ajustes del sistema.",
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                color = pixelSecondaryText(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Surface(
                            color = pixelCardColor(),
                            border = pixelSubtleBorder(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(PixelSpacing.StepMedium),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Recordatorio diario",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pixelPrimaryText(),
                                    )
                                    Text(
                                        text = when {
                                            reminderCreated && createdReminderMinutes >= 0 ->
                                                "Un aviso general a las " +
                                                    formatReminderMinutes(createdReminderMinutes)
                                            parseReminderMinutes(reminderTimeText) != null ->
                                                "Un aviso general a las $reminderTimeText"
                                            else -> "Un aviso general cada día"
                                        },
                                        fontSize = 14.sp,
                                        color = pixelSecondaryText(),
                                    )
                                }
                                Switch(
                                    checked = reminderOn,
                                    onCheckedChange = { checked ->
                                        reminderOn = checked
                                        if (checked) timeError = null
                                    },
                                    enabled = !pending,
                                )
                            }
                        }
                        if (reminderOn) {
                            Text(
                                text = "Hora",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = pixelPrimaryText(),
                            )
                            OutlinedTextField(
                                value = reminderTimeText,
                                onValueChange = { newText ->
                                    if (newText.length <= 5 &&
                                        newText.all { it.isDigit() || it == ':' }
                                    ) {
                                        reminderTimeText = newText
                                        timeError = null
                                    }
                                },
                                placeholder = { Text(text = "Ej.: 09:00", fontSize = 14.sp) },
                                // M4: teclado de texto para poder escribir
                                // los dos puntos (el filtro solo admite
                                // dígitos y ':').
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                ),
                                singleLine = true,
                                enabled = !pending,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = pixelPrimaryColor(),
                                    unfocusedBorderColor = pixelBorderColor(),
                                    focusedContainerColor = pixelCardColor(),
                                    unfocusedContainerColor = pixelCardColor(),
                                    disabledContainerColor = pixelDisabledContainer(),
                                    cursorColor = pixelPrimaryColor(),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PixelSpacing.FieldHeight),
                            )
                            if (timeError != null) {
                                Text(
                                    text = timeError.orEmpty(),
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    color = pixelErrorText(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            // M3: si el recordatorio ya está creado y el
                            // campo muestra otra hora, se avisa de la hora
                            // real ya creada; no se crea otro ni se mueve
                            // el aviso en silencio.
                            if (reminderCreated && createdReminderMinutes >= 0 &&
                                parseReminderMinutes(reminderTimeText) != createdReminderMinutes
                            ) {
                                Text(
                                    text = "Recordatorio ya creado a las " +
                                        formatReminderMinutes(createdReminderMinutes),
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    color = pixelSecondaryText(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    3 -> {
                        Text(
                            text = "Misiones",
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = missionCountLabel(missions.size),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelSecondaryText(),
                        )
                        Text(
                            text = "Elige al menos una para continuar. " +
                                "Al marcarla se crea al momento.",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelSecondaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        missionTemplates.forEach { template ->
                            TemplateRow(
                                title = template.name,
                                subtitle = template.subtitle,
                                iconKey = template.iconKey,
                                selected = template.key in selectedMissionKeys,
                                enabled = !pending,
                                onClick = { toggleMissionTemplate(template) },
                            )
                        }
                        PixelTonalButton(
                            text = "Añadir mi misión",
                            onClick = { showNewMission = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PixelSpacing.ButtonHeight),
                            enabled = !pending,
                        )
                    }

                    4 -> {
                        Text(
                            text = "Castigos",
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = punishmentCountLabel(punishmentDefs.size),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelSecondaryText(),
                        )
                        Text(
                            text = "Elige al menos uno para continuar. " +
                                "Al marcarlo se guarda al momento.",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelSecondaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        punishmentSuggestions.forEach { suggestion ->
                            TemplateRow(
                                title = suggestion.name,
                                subtitle = "Reto castigo",
                                iconKey = suggestion.iconKey,
                                selected = suggestion.key in selectedPunishmentKeys,
                                enabled = !pending,
                                onClick = { togglePunishmentSuggestion(suggestion) },
                            )
                        }
                        Surface(
                            color = pixelCardColor(),
                            border = pixelSubtleBorder(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(PixelSpacing.StepMedium),
                                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                            ) {
                                OutlinedTextField(
                                    value = customPunishmentName,
                                    onValueChange = { newText ->
                                        if (newText.length <= 60) customPunishmentName = newText
                                    },
                                    label = {
                                        Text(text = "Nombre del castigo", fontSize = 14.sp)
                                    },
                                    placeholder = {
                                        Text(text = "Ej.: Caminar 1 km", fontSize = 14.sp)
                                    },
                                    singleLine = true,
                                    enabled = !pending,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = pixelPrimaryColor(),
                                        unfocusedBorderColor = pixelBorderColor(),
                                        focusedContainerColor = pixelCardColor(),
                                        unfocusedContainerColor = pixelCardColor(),
                                        disabledContainerColor = pixelDisabledContainer(),
                                        cursorColor = pixelPrimaryColor(),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PixelSpacing.FieldHeight),
                                )
                                PixelActionButton(
                                    text = "Añadir castigo",
                                    onClick = { addCustomPunishment() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PixelSpacing.ButtonHeight),
                                    enabled = !pending && customPunishmentName.isNotBlank(),
                                )
                            }
                        }
                    }

                    5 -> {
                        Text(
                            text = "Caprichos",
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = treatCountLabel(blackItemDefs.size),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelSecondaryText(),
                        )
                        Text(
                            text = "Elige al menos uno para continuar. " +
                                "Al marcarlo se crea con 50 monedas y límite semanal.",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelSecondaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        treatSuggestions.forEach { suggestion ->
                            TemplateRow(
                                title = suggestion.name,
                                subtitle = "50 monedas · 1 por semana",
                                iconKey = suggestion.iconKey,
                                selected = suggestion.key in selectedTreatKeys,
                                enabled = !pending,
                                onClick = { toggleTreatSuggestion(suggestion) },
                            )
                        }
                        Surface(
                            color = pixelCardColor(),
                            border = pixelSubtleBorder(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(PixelSpacing.StepMedium),
                                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                            ) {
                                Text(
                                    text = "Nombre del capricho",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pixelPrimaryText(),
                                )
                                OutlinedTextField(
                                    value = customTreatName,
                                    onValueChange = { newText ->
                                        if (newText.length <= 60) customTreatName = newText
                                    },
                                    placeholder = {
                                        Text(text = "Ej.: Hamburguesa", fontSize = 14.sp)
                                    },
                                    singleLine = true,
                                    enabled = !pending,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = pixelPrimaryColor(),
                                        unfocusedBorderColor = pixelBorderColor(),
                                        focusedContainerColor = pixelCardColor(),
                                        unfocusedContainerColor = pixelCardColor(),
                                        disabledContainerColor = pixelDisabledContainer(),
                                        cursorColor = pixelPrimaryColor(),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PixelSpacing.FieldHeight),
                                )
                                Text(
                                    text = "Precio en monedas",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pixelPrimaryText(),
                                )
                                OutlinedTextField(
                                    value = customTreatPriceText,
                                    onValueChange = { newText ->
                                        if (newText.length <= 9) customTreatPriceText = newText
                                    },
                                    placeholder = {
                                        Text(text = "Ej.: 50", fontSize = 14.sp)
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                    ),
                                    singleLine = true,
                                    enabled = !pending,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = pixelPrimaryColor(),
                                        unfocusedBorderColor = pixelBorderColor(),
                                        focusedContainerColor = pixelCardColor(),
                                        unfocusedContainerColor = pixelCardColor(),
                                        disabledContainerColor = pixelDisabledContainer(),
                                        cursorColor = pixelPrimaryColor(),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PixelSpacing.FieldHeight),
                                )
                                if (customTreatPriceText.isNotEmpty() && !customTreatPriceValid) {
                                    Text(
                                        text = "Escribe un precio de al menos 1 moneda.",
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp,
                                        color = pixelErrorText(),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Text(
                                    text = "Límite",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pixelPrimaryText(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                                ) {
                                    listOf(
                                        BlackLimitType.WEEKLY to "1 por semana",
                                        BlackLimitType.MONTHLY to "1 por mes",
                                    ).forEach { (option, label) ->
                                        FilterChip(
                                            selected = customTreatLimit == option,
                                            onClick = {
                                                customTreatLimitName = option.name
                                            },
                                            enabled = !pending,
                                            label = {
                                                Text(
                                                    text = label,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    maxLines = 1,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            },
                                            shape = RoundedCornerShape(percent = 50),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = pixelCardColor(),
                                                labelColor = pixelSecondaryText(),
                                                selectedContainerColor = PixelColors.Accent,
                                                selectedLabelColor = PixelColors.CardWhite,
                                                disabledContainerColor = pixelDisabledContainer(),
                                                disabledSelectedContainerColor = pixelDisabledContainer(),
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp),
                                        )
                                    }
                                }
                                PixelActionButton(
                                    text = "Añadir capricho",
                                    onClick = { addCustomTreat() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PixelSpacing.ButtonHeight),
                                    enabled = !pending &&
                                        customTreatName.isNotBlank() && customTreatPriceValid,
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "Resumen",
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (summaryName.isNotBlank()) {
                            Text(
                                text = "Hola, $summaryName",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = pixelPrimaryText(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Surface(
                            color = pixelCardColor(),
                            border = pixelSubtleBorder(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(PixelSpacing.StepLarge),
                                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
                            ) {
                                Text(
                                    text = "Nombre: $summaryName",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pixelPrimaryText(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    text = "Misiones: ${missions.size}",
                                    fontSize = 16.sp,
                                    color = pixelPrimaryText(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    text = "Castigos: ${punishmentDefs.size}",
                                    fontSize = 16.sp,
                                    color = pixelPrimaryText(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    text = "Caprichos: ${blackItemDefs.size}",
                                    fontSize = 16.sp,
                                    color = pixelPrimaryText(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    text = "Notificaciones: $notifStatus",
                                    fontSize = 16.sp,
                                    color = pixelPrimaryText(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Text(
                            text = "Tu día de edición",
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = pixelPrimaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..7).chunked(3).forEach { rowDays ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowDays.forEach { day ->
                                        val dayName = weekdayNameInSpanish(day)
                                        val label = dayName.substring(0, 1)
                                            .uppercase(Locale.ROOT) + dayName.substring(1)
                                        FilterChip(
                                            selected = editWeekdayChoice == day,
                                            onClick = {
                                                editWeekdayChoice = day
                                                editWeekdayChoiceDirty = true
                                            },
                                            enabled = !pending,
                                            label = {
                                                Text(
                                                    text = label,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    maxLines = 1,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            },
                                            shape = RoundedCornerShape(percent = 50),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = pixelCardColor(),
                                                labelColor = pixelSecondaryText(),
                                                selectedContainerColor = PixelColors.Accent,
                                                selectedLabelColor = PixelColors.CardWhite,
                                                disabledContainerColor = pixelDisabledContainer(),
                                                disabledSelectedContainerColor = pixelDisabledContainer(),
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp),
                                        )
                                    }
                                    repeat(3 - rowDays.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Text(
                            text = "Desde ahora solo podrás editar en $editWeekdayChoiceName; " +
                                "los cambios se aplicarán el $nextEditWeekdayChoiceName a las 00:00. " +
                                "Podrás cambiar este día cuando quieras en Configuración.",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = pixelSecondaryText(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (errorMessage != null) {
                OnboardingMessage(
                    text = errorMessage.orEmpty(),
                    isError = true,
                    modifier = Modifier.padding(top = PixelSpacing.StepMedium),
                )
            }
            if (infoMessage != null) {
                OnboardingMessage(
                    text = infoMessage.orEmpty(),
                    isError = false,
                    modifier = Modifier.padding(top = PixelSpacing.StepMedium),
                )
            }

            // Pie fijo: Atrás (tonal) + acción principal (Continuar /
            // Empezar), ambos de 48 dp en la zona del pulgar.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = PixelSpacing.StepMedium,
                        bottom = PixelSpacing.StepLarge,
                    ),
                horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
            ) {
                if (step > 0) {
                    PixelTonalButton(
                        text = "Atrás",
                        onClick = { if (!pending) step-- },
                        modifier = Modifier
                            .weight(1f)
                            .height(PixelSpacing.ButtonHeight),
                        enabled = !pending,
                    )
                    PixelActionButton(
                        text = primaryText,
                        onClick = { primaryAction() },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(PixelSpacing.ButtonHeight),
                        enabled = primaryEnabled,
                    )
                } else {
                    PixelActionButton(
                        text = primaryText,
                        onClick = { primaryAction() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.ButtonHeight),
                        enabled = primaryEnabled,
                    )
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
                    infoMessage = "Misión programada: se aplicará el $nextEditWeekdayChoiceName"
                    errorMessage = null
                } else {
                    infoMessage = null
                }
            },
            onError = { message ->
                // El diálogo ya muestra el mensaje tal cual; se deja también
                // en el asistente para que siga visible al cerrarlo.
                errorMessage = message
            },
        )
    }
}

/** Aviso visible del asistente (error en rojo, información en verde). */
@Composable
private fun OnboardingMessage(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (isError) pixelErrorText() else pixelGreenText()
    Surface(
        color = pixelCardElevatedColor(),
        border = BorderStroke(1.dp, color),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = color,
            modifier = Modifier.padding(PixelSpacing.StepMedium),
        )
    }
}

/**
 * Fila marcable de plantilla/sugerencia: loseta con el icono del catálogo,
 * nombre y subtítulo descriptivo, y marca de verificación cuando está
 * seleccionada (nunca solo color). Al tocarla se crea/borra al momento.
 *
 * Accesibilidad: la misma superficie es `selectable` con rol Checkbox y
 * la fila fusiona su semántica (`mergeDescendants`), así TalkBack anuncia
 * el nombre una sola vez junto al estado (marcada/sin marcar) y
 * uiautomator ve el nodo checkable con su `selected`/`checked`. El
 * `Surface` ya no lleva `onClick` propio para no duplicar el manejador.
 */
@Composable
private fun TemplateRow(
    title: String,
    subtitle: String,
    iconKey: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = pixelCardColor(),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) PixelColors.Accent else pixelBorderColor(),
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.selected = selected
            }
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Checkbox,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(PixelSpacing.StepMedium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(pixelSurfaceVariantColor(), RoundedCornerShape(12.dp))
                    .border(1.dp, pixelBorderColor(), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                PixelMissionIcon(
                    iconKey = iconKey,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    maxLines = 2,
                )
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    color = pixelSecondaryText(),
                    maxLines = 2,
                )
            }
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_check),
                    contentDescription = null,
                    tint = PixelColors.AccentText,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Datos fijos del asistente (spec §2): plantillas y sugerencias.
// ---------------------------------------------------------------------------

private const val NOTIF_GRANTED = "activadas"
private const val NOTIF_DENIED = "denegadas"
private const val NOTIF_OMITTED = "omitidas"

private data class MissionTemplate(
    val key: String,
    val name: String,
    val subtitle: String,
    val iconKey: String,
    val frequency: MissionFrequency,
    val targetQty: Int,
    val verifyType: VerifyType = VerifyType.MANUAL,
    val timerMinutes: Int = 0,
    val healthKind: HealthKind = HealthKind.STEPS,
)

private val missionTemplates: List<MissionTemplate> = listOf(
    MissionTemplate(
        key = "leer",
        name = "Leer 20 minutos",
        subtitle = "Diaria · Objetivo 1 · Manual",
        iconKey = "leaf",
        frequency = MissionFrequency.DAILY,
        targetQty = 1,
    ),
    MissionTemplate(
        key = "beber",
        name = "Beber 2 vasos de agua",
        subtitle = "Diaria · Objetivo 2 · Manual",
        iconKey = "water",
        frequency = MissionFrequency.DAILY,
        targetQty = 2,
    ),
    MissionTemplate(
        key = "caminar",
        name = "Caminar 8.000 pasos",
        subtitle = "Diaria · Objetivo 8.000 · Health Connect",
        iconKey = "walk",
        frequency = MissionFrequency.DAILY,
        targetQty = 8000,
        verifyType = VerifyType.HEALTH_CONNECT,
        healthKind = HealthKind.STEPS,
    ),
    MissionTemplate(
        key = "meditar",
        name = "Meditar 10 minutos",
        subtitle = "Diaria · Temporizador de 10 minutos",
        iconKey = "sun",
        frequency = MissionFrequency.DAILY,
        targetQty = 1,
        verifyType = VerifyType.TIMER,
        timerMinutes = 10,
    ),
    MissionTemplate(
        key = "entrenar",
        name = "Entrenar 30 minutos",
        subtitle = "Semanal · Objetivo 1 · Manual",
        iconKey = "star",
        frequency = MissionFrequency.WEEKLY,
        targetQty = 1,
    ),
)

private data class PunishmentSuggestion(
    val key: String,
    val name: String,
    val iconKey: String,
)

private val punishmentSuggestions: List<PunishmentSuggestion> = listOf(
    PunishmentSuggestion("sin_videojuegos", "Sin videojuegos hoy", "moon"),
    PunishmentSuggestion("sin_movil", "10 minutos sin móvil", "sun"),
    PunishmentSuggestion("ordenar_habitacion", "Ordenar la habitación", "star"),
    PunishmentSuggestion("ducha_fria", "Ducha fría", "water"),
)

private data class TreatSuggestion(
    val key: String,
    val name: String,
    val iconKey: String,
)

private val treatSuggestions: List<TreatSuggestion> = listOf(
    TreatSuggestion("serie", "Ver una serie", "moon"),
    TreatSuggestion("videojuegos", "Videojuegos 1 hora", "star"),
    TreatSuggestion("comer_fuera", "Comer fuera", "sun"),
    TreatSuggestion("postre", "Mi postre favorito", "heart"),
)

private val welcomeLines: List<Pair<Int, String>> = listOf(
    R.drawable.ic_lucide_sprout to "Tus hábitos se convierten en misiones",
    R.drawable.ic_lucide_circle_dollar_sign to "Gana monedas y vida al completarlas",
    R.drawable.ic_lucide_flame to "Completa tu día para mantener la racha",
)

private fun missionCountLabel(count: Int): String =
    if (count == 1) "1 misión" else "$count misiones"

private fun punishmentCountLabel(count: Int): String =
    if (count == 1) "1 castigo" else "$count castigos"

private fun treatCountLabel(count: Int): String =
    if (count == 1) "1 capricho" else "$count caprichos"

private val reminderTimePattern = Regex("""^([01]\d|2[0-3]):([0-5]\d)$""")

/** Minutos del día → «HH:mm» (540 → «09:00»). */
private fun formatReminderMinutes(minutesOfDay: Int): String {
    val minutes = minutesOfDay.coerceIn(0, 23 * 60 + 59)
    return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)
}

/** «09:00» → minutos del día (540); texto inválido → null. */
private fun parseReminderMinutes(text: String): Int? {
    val match = reminderTimePattern.matchEntire(text.trim()) ?: return null
    val (hours, minutes) = match.destructured
    return hours.toInt() * 60 + minutes.toInt()
}

/** Permiso de notificaciones concedido (o no exigible antes de Android 13). */
private fun hasNotificationsPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
}
