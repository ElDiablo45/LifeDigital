package com.dblife.app.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.BlackItemDef
import com.dblife.app.domain.BlackLimitType
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.Mission
import com.dblife.app.domain.Player
import com.dblife.app.domain.Reminder
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.VerifyType
import com.dblife.app.ui.components.MissionIconCatalog
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale

/**
 * Configuración (Fase 2): se abre desde Inicio (no es una pestaña).
 *
 * Secciones: configuración inicial (terminarla activa el bloqueo de lunes),
 * misiones (editar/borrar), retos castigo (añadir/borrar), caprichos del
 * mercado negro (Fase 3: añadir/editar/borrar con límite semanal o mensual,
 * tras los retos y antes de la resurrección), recordatorios y estado de
 * Health Connect (Fase 4, tras los caprichos y antes de la resurrección) y
 * misión de resurrección (nombre y objetivo; se conserva el `iconKey` actual).
 *
 * Cada resultado del repositorio se muestra como texto visible:
 * `SCHEDULED_TUESDAY` avisa de que se aplicará el martes y lo aplicado al
 * instante lo confirma. Las `IllegalStateException` de gating se muestran
 * tal cual, en español, sin sustituirlas por un genérico. Mientras hay una
 * operación en curso (`pending` global), los botones están deshabilitados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
    val reminders by repository.reminders.collectAsStateWithLifecycle(
        initialValue = emptyList(),
    )

    // Estado de Health Connect para la línea de estado de esta pantalla:
    // se lee con degradación segura (en Robolectric sale «no disponible»).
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
    val resurrection by repository.resurrection.collectAsStateWithLifecycle(
        initialValue = ResurrectionMission(
            name = "Misión de resurrección",
            iconKey = "heart",
            targetQty = 1,
            verifyType = VerifyType.MANUAL,
            currentQty = 0,
        ),
    )

    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var newPunishmentName by remember { mutableStateOf("") }
    var editingMission by remember { mutableStateOf<Mission?>(null) }
    var newBlackName by remember { mutableStateOf("") }
    var newBlackPriceText by remember { mutableStateOf("") }
    var newBlackLimit by remember { mutableStateOf(BlackLimitType.WEEKLY) }
    var newBlackIconKey by remember { mutableStateOf(MissionIconCatalog.first().key) }
    var editingBlackItem by remember { mutableStateOf<BlackItemDef?>(null) }
    var showAddReminder by remember { mutableStateOf(false) }
    val newBlackPrice = newBlackPriceText.trim().toIntOrNull()
    val newBlackPriceValid = newBlackPrice != null && newBlackPrice >= 1

    // Campos de la misión de resurrección: se sincronizan con el flujo solo
    // hasta que el usuario empieza a editar (dirty) para no pisar su texto.
    var resurrectionName by remember { mutableStateOf("") }
    var resurrectionTarget by remember { mutableIntStateOf(1) }
    var resurrectionDirty by remember { mutableStateOf(false) }
    LaunchedEffect(resurrection.name, resurrection.targetQty, resurrectionDirty) {
        if (!resurrectionDirty) {
            resurrectionName = resurrection.name
            resurrectionTarget = resurrection.targetQty.coerceAtLeast(1)
        }
    }

    fun showScheduling(scheduling: ChangeScheduling, appliedText: String, scheduledText: String) {
        errorMessage = null
        infoMessage = if (scheduling == ChangeScheduling.SCHEDULED_TUESDAY) {
            scheduledText
        } else {
            appliedText
        }
    }

    fun showError(e: Exception, fallback: String) {
        errorMessage = e.message?.takeIf { it.isNotBlank() } ?: fallback
        infoMessage = null
    }

    fun finishInitialSetup() {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                repository.completeInitialSetup()
                infoMessage = "Configuración inicial terminada. " +
                    "Solo puedes editar en lunes; los cambios se aplican el martes."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo terminar la configuración inicial.")
            } finally {
                pending = false
            }
        }
    }

    fun deleteMission(mission: Mission) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.deleteMission(mission.id)
                showScheduling(
                    scheduling,
                    appliedText = "Misión «${mission.name}» borrada.",
                    scheduledText = "Borrado de la misión programado: se aplicará el martes",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar la misión.")
            } finally {
                pending = false
            }
        }
    }

    fun addPunishment() {
        val cleanName = newPunishmentName.trim()
        if (pending || cleanName.isEmpty()) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val newId = repository.addPunishment(cleanName)
                newPunishmentName = ""
                errorMessage = null
                infoMessage = if (newId == -1L) {
                    "Reto programado: se aplicará el martes"
                } else {
                    "Reto añadido."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo añadir el reto.")
            } finally {
                pending = false
            }
        }
    }

    fun deletePunishment(id: Long, name: String) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.deletePunishment(id)
                showScheduling(
                    scheduling,
                    appliedText = "Reto «$name» borrado.",
                    scheduledText = "Borrado del reto programado: se aplicará el martes",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar el reto.")
            } finally {
                pending = false
            }
        }
    }

    fun addBlackItem() {
        val cleanName = newBlackName.trim()
        val price = newBlackPrice
        if (pending || cleanName.isEmpty() || price == null || price < 1) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val newId = repository.addBlackItem(
                    name = cleanName,
                    iconKey = newBlackIconKey,
                    priceCoins = price,
                    limitType = newBlackLimit,
                )
                newBlackName = ""
                newBlackPriceText = ""
                newBlackLimit = BlackLimitType.WEEKLY
                newBlackIconKey = MissionIconCatalog.first().key
                errorMessage = null
                infoMessage = if (newId == -1L) {
                    "Capricho programado: se aplicará el martes"
                } else {
                    "Capricho añadido."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo añadir el capricho.")
            } finally {
                pending = false
            }
        }
    }

    fun deleteBlackItem(def: BlackItemDef) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.deleteBlackItem(def.id)
                showScheduling(
                    scheduling,
                    appliedText = "Capricho borrado.",
                    scheduledText = "Borrado del capricho programado: se aplicará el martes",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar el capricho.")
            } finally {
                pending = false
            }
        }
    }

    // Permiso de notificaciones solo al activar/añadir el primer
    // recordatorio: si se deniega, el aviso no sonará pero el
    // recordatorio queda guardado igual (nota visible en la sección).
    val ensureNotificationsPermission = rememberEnsureNotificationsPermission(
        onDenied = {
            infoMessage = "Si deniegas el permiso de notificaciones, los avisos no sonarán."
        },
    )

    fun deleteReminder(reminder: Reminder) {
        if (pending) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                repository.deleteReminder(reminder.id)
                errorMessage = null
                infoMessage = "Recordatorio borrado."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo borrar el recordatorio.")
            } finally {
                pending = false
            }
        }
    }

    fun setReminderEnabled(reminder: Reminder, enabled: Boolean) {
        if (pending) return
        fun toggle() {
            pending = true
            errorMessage = null
            infoMessage = null
            scope.launch {
                try {
                    repository.setReminderEnabled(reminder.id, enabled)
                    errorMessage = null
                    infoMessage = if (enabled) {
                        "Recordatorio activado."
                    } else {
                        "Recordatorio desactivado."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    showError(e, "No se pudo guardar el recordatorio.")
                } finally {
                    pending = false
                }
            }
        }
        // Al activar el primero se pide el permiso de notificaciones.
        if (enabled && reminders.none { it.enabled }) {
            ensureNotificationsPermission { toggle() }
        } else {
            toggle()
        }
    }

    // «Conceder permiso» abre la pantalla del sistema de Health Connect
    // solo con los tipos que faltan para las misiones de salud existentes
    // (permisos mínimos); al volver se refrescan el estado leído por la UI
    // y el progreso del repositorio.
    val healthPermissionRequester = rememberHealthPermissionRequester(
        onResult = {
            pending = false
            healthRefreshKey++
            scope.launch {
                try {
                    repository.refreshHealthProgress()
                    errorMessage = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    showError(e, "No se pudo actualizar el progreso de salud.")
                }
            }
        },
    )

    fun requestMissingHealthPermissions() {
        if (pending) return
        val neededKinds = missions
            .map { it.mission }
            .filter { it.verifyType == VerifyType.HEALTH_CONNECT }
            .map { it.healthKind }
            .toSet()
        val missingKinds = neededKinds - healthUiState.grantedKinds
        if (missingKinds.isEmpty()) return
        pending = true
        errorMessage = null
        infoMessage = null
        healthPermissionRequester(missingKinds)
    }

    fun saveResurrection() {
        val cleanName = resurrectionName.trim()
        if (pending || cleanName.isEmpty()) return
        pending = true
        errorMessage = null
        infoMessage = null
        scope.launch {
            try {
                val scheduling = repository.saveResurrectionConfig(
                    name = cleanName,
                    iconKey = resurrection.iconKey,
                    targetQty = resurrectionTarget,
                )
                showScheduling(
                    scheduling,
                    appliedText = "Misión de resurrección guardada.",
                    scheduledText = "Misión de resurrección programada: se aplicará el martes",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e, "No se pudo guardar la misión de resurrección.")
            } finally {
                pending = false
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PixelColors.SoftLavenderBg),
        contentPadding = PaddingValues(
            start = PixelSpacing.ScreenMargin,
            end = PixelSpacing.ScreenMargin,
            top = PixelSpacing.StepLarge,
            bottom = PixelSpacing.ScrollEndPadding,
        ),
        // El hueco entre elementos es el inferior de sección (10 dp); el
        // superior de cada título (24 dp en total) lo añade SectionTitle.
        verticalArrangement = Arrangement.spacedBy(PixelSpacing.SectionGapBottom),
    ) {
        item(key = "header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Configuración",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.ShopPurpleTop,
                        contentColor = PixelColors.Cream,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(PixelSpacing.ButtonHeight),
                ) {
                    Text(text = "Volver", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (errorMessage != null) {
            item(key = "error") {
                MessageSurface(
                    text = errorMessage.orEmpty(),
                    borderColor = PixelColors.ErrorRed,
                    textColor = PixelColors.ErrorRed,
                )
            }
        }
        if (infoMessage != null) {
            item(key = "info") {
                MessageSurface(
                    text = infoMessage.orEmpty(),
                    borderColor = PixelColors.GreenDark,
                    textColor = PixelColors.GreenDark,
                )
            }
        }

        // --- Configuración inicial -------------------------------------
        item(key = "inicial-header") {
            SectionTitle(text = "Configuración inicial")
        }
        item(key = "inicial-card") {
            Surface(
                color = PixelColors.CardWhite,
                border = BorderStroke(1.5.dp, Color(0xFFE4DCF8)),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!player.setupCompleted) {
                        Text(
                            text = "Estás en la configuración inicial: " +
                                "los cambios se aplican al instante.",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = PixelColors.Ink,
                        )
                        ConfigActionButton(
                            text = "Terminar configuración inicial",
                            enabled = !pending,
                            containerColor = PixelColors.GreenAction,
                            contentColor = PixelColors.Cream,
                            onClick = { finishInitialSetup() },
                        )
                    } else {
                        Text(
                            text = "Solo puedes editar en lunes; los cambios se aplican el martes",
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = PixelColors.Ink,
                        )
                    }
                }
            }
        }

        // --- Misiones ---------------------------------------------------
        item(key = "misiones-header") {
            SectionTitle(text = "Misiones")
        }
        if (missions.isEmpty()) {
            item(key = "misiones-vacio") {
                Text(
                    text = "Todavía no tienes misiones.",
                    fontSize = 15.sp,
                    color = PixelColors.WoodDark,
                )
            }
        } else {
            items(
                items = missions,
                key = { "config-mission-${it.mission.id}" },
            ) { progress ->
                val mission = progress.mission
                val linkedPunishment = mission.punishmentId?.let { punishmentId ->
                    punishmentDefs.firstOrNull { it.id == punishmentId }?.name
                }
                Surface(
                    color = PixelColors.CardWhite,
                    border = BorderStroke(1.5.dp, Color(0xFFE4DCF8)),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = mission.name,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Ink,
                        )
                        Text(
                            text = "Frecuencia: ${frequencyLabelLower(mission.frequency)}",
                            fontSize = 14.sp,
                            color = PixelColors.WoodDark,
                        )
                        Text(
                            text = "Objetivo: ${mission.targetQty}",
                            fontSize = 14.sp,
                            color = PixelColors.WoodDark,
                        )
                        Text(
                            text = if (linkedPunishment != null) {
                                "Reto si falla: $linkedPunishment"
                            } else {
                                "Reto si falla: Primero de la lista"
                            },
                            fontSize = 14.sp,
                            color = PixelColors.WoodDark,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { editingMission = mission },
                                enabled = !pending,
                                shape = RoundedCornerShape(percent = 50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PixelColors.GoldAction,
                                    contentColor = PixelColors.Ink,
                                    disabledContainerColor = PixelColors.DisabledBg,
                                    disabledContentColor = PixelColors.DisabledInk,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(text = "Editar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { deleteMission(mission) },
                                enabled = !pending,
                                shape = RoundedCornerShape(percent = 50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PixelColors.ShopPurpleTop,
                                    contentColor = PixelColors.Cream,
                                    disabledContainerColor = PixelColors.DisabledBg,
                                    disabledContentColor = PixelColors.DisabledInk,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(text = "Borrar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // --- Retos castigo ---------------------------------------------
        item(key = "retos-header") {
            SectionTitle(text = "Retos castigo")
        }
        item(key = "retos-form") {
            Column(verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall)) {
                OutlinedTextField(
                    value = newPunishmentName,
                    onValueChange = {
                        if (it.length <= 60) newPunishmentName = it
                    },
                    label = { Text(text = "Nombre del reto castigo", fontSize = 14.sp) },
                    placeholder = { Text(text = "Ej.: Caminar 1 km", fontSize = 14.sp) },
                    singleLine = true,
                    enabled = !pending,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PixelColors.ShopPurpleTop,
                        unfocusedBorderColor = Color(0xFFCBBFE8),
                        focusedContainerColor = PixelColors.CardWhite,
                        unfocusedContainerColor = PixelColors.CardWhite,
                        cursorColor = PixelColors.ShopPurpleTop,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.FieldHeight),
                )
                ConfigActionButton(
                    text = "Añadir reto",
                    enabled = !pending && newPunishmentName.isNotBlank(),
                    containerColor = PixelColors.GreenAction,
                    contentColor = PixelColors.Cream,
                    onClick = { addPunishment() },
                )
            }
        }
        if (punishmentDefs.isEmpty()) {
            item(key = "retos-vacio") {
                Text(
                    text = "Todavía no tienes retos castigo.",
                    fontSize = 15.sp,
                    color = PixelColors.WoodDark,
                )
            }
        } else {
            items(
                items = punishmentDefs,
                key = { "retos-${it.id}" },
            ) { def ->
                Surface(
                    color = PixelColors.CardWhite,
                    border = BorderStroke(1.5.dp, Color(0xFFE4DCF8)),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Text(
                            text = def.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Ink,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { deletePunishment(def.id, def.name) },
                            enabled = !pending,
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.ShopPurpleTop,
                                contentColor = PixelColors.Cream,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(PixelSpacing.ButtonHeight),
                        ) {
                            Text(text = "Borrar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // --- Caprichos del mercado negro (Fase 3) -----------------------
        item(key = "caprichos-header") {
            SectionTitle(text = "Caprichos del mercado negro")
        }
        item(key = "caprichos-form") {
            Surface(
                color = PixelColors.CardWhite,
                border = BorderStroke(1.5.dp, Color(0xFFE4DCF8)),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    // Etiquetas con el mismo gap (8 dp) sobre su campo.
                    verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                ) {
                    // Títulos fijos sobre los campos (como en la misión de
                    // resurrección): la etiqueta precede siempre a su campo
                    // en el árbol y no se solapa con el texto al escribir.
                    Text(
                        text = "Nombre del capricho",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    OutlinedTextField(
                        value = newBlackName,
                        onValueChange = {
                            if (it.length <= 60) newBlackName = it
                        },
                        placeholder = { Text(text = "Ej.: Hamburguesa", fontSize = 14.sp) },
                        singleLine = true,
                        enabled = !pending,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PixelColors.ShopPurpleTop,
                            unfocusedBorderColor = Color(0xFFCBBFE8),
                            focusedContainerColor = PixelColors.CardWhite,
                            unfocusedContainerColor = PixelColors.CardWhite,
                            disabledContainerColor = PixelColors.DisabledBg,
                            cursorColor = PixelColors.ShopPurpleTop,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.FieldHeight),
                    )
                    Text(
                        text = "Precio en monedas",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    OutlinedTextField(
                        value = newBlackPriceText,
                        onValueChange = {
                            if (it.length <= 9) newBlackPriceText = it
                        },
                        placeholder = { Text(text = "Ej.: 5", fontSize = 14.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = !pending,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PixelColors.ShopPurpleTop,
                            unfocusedBorderColor = Color(0xFFCBBFE8),
                            focusedContainerColor = PixelColors.CardWhite,
                            unfocusedContainerColor = PixelColors.CardWhite,
                            disabledContainerColor = PixelColors.DisabledBg,
                            cursorColor = PixelColors.ShopPurpleTop,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.FieldHeight),
                    )
                    Text(
                        text = "Límite",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    BlackLimitSelector(
                        limitType = newBlackLimit,
                        enabled = !pending,
                        onSelect = { newBlackLimit = it },
                    )
                    Text(
                        text = "Icono",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    BlackIconGrid(
                        iconKey = newBlackIconKey,
                        enabled = !pending,
                        onSelect = { newBlackIconKey = it },
                    )
                    ConfigActionButton(
                        text = "Añadir capricho",
                        enabled = !pending && newBlackName.isNotBlank() && newBlackPriceValid,
                        containerColor = PixelColors.GreenAction,
                        contentColor = PixelColors.Cream,
                        onClick = { addBlackItem() },
                    )
                }
            }
        }
        if (blackItemDefs.isEmpty()) {
            item(key = "caprichos-vacio") {
                Text(
                    text = "Todavía no tienes caprichos.",
                    fontSize = 15.sp,
                    color = PixelColors.WoodDark,
                )
            }
        } else {
            items(
                items = blackItemDefs,
                key = { "caprichos-${it.id}" },
            ) { def ->
                Surface(
                    color = PixelColors.CardWhite,
                    border = BorderStroke(1.5.dp, Color(0xFFE4DCF8)),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(Color(0xFFF0EBFF), RoundedCornerShape(14.dp))
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                PixelMissionIcon(
                                    iconKey = def.iconKey,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = def.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PixelColors.Ink,
                                    maxLines = 2,
                                )
                                Text(
                                    text = "${def.priceCoins} monedas",
                                    fontSize = 14.sp,
                                    color = PixelColors.WoodDark,
                                )
                                Text(
                                    text = blackLimitLabel(def.limitType),
                                    fontSize = 14.sp,
                                    color = PixelColors.WoodDark,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { editingBlackItem = def },
                                enabled = !pending,
                                shape = RoundedCornerShape(percent = 50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PixelColors.GoldAction,
                                    contentColor = PixelColors.Ink,
                                    disabledContainerColor = PixelColors.DisabledBg,
                                    disabledContentColor = PixelColors.DisabledInk,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(text = "Editar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { deleteBlackItem(def) },
                                enabled = !pending,
                                shape = RoundedCornerShape(percent = 50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PixelColors.ShopPurpleTop,
                                    contentColor = PixelColors.Cream,
                                    disabledContainerColor = PixelColors.DisabledBg,
                                    disabledContentColor = PixelColors.DisabledInk,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(PixelSpacing.ButtonHeight),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(text = "Borrar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // --- Recordatorios (Fase 4) ------------------------------------
        item(key = "recordatorios-header") {
            SectionTitle(text = "Recordatorios")
        }
        item(key = "recordatorios-add") {
            Column(verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall)) {
                ConfigActionButton(
                    text = "Añadir recordatorio",
                    enabled = !pending,
                    containerColor = PixelColors.GreenAction,
                    contentColor = PixelColors.Cream,
                    onClick = { showAddReminder = true },
                )
                Text(
                    text = "Si deniegas el permiso de notificaciones, los avisos no sonarán.",
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = PixelColors.WoodDark,
                )
            }
        }
        if (reminders.isEmpty()) {
            item(key = "recordatorios-vacio") {
                Text(
                    text = "Todavía no tienes recordatorios.",
                    fontSize = 15.sp,
                    color = PixelColors.WoodDark,
                )
            }
        } else {
            items(
                items = reminders,
                key = { "recordatorio-${it.id}" },
            ) { reminder ->
                Surface(
                    color = PixelColors.CardWhite,
                    border = BorderStroke(1.5.dp, Color(0xFFE4DCF8)),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = reminderTimeLabel(reminder.timeMinutesOfDay),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = PixelColors.Ink,
                            )
                            Text(
                                text = reminder.missionName ?: "General",
                                fontSize = 14.sp,
                                color = PixelColors.WoodDark,
                                maxLines = 2,
                            )
                        }
                        Switch(
                            checked = reminder.enabled,
                            onCheckedChange = { enabled ->
                                setReminderEnabled(reminder, enabled)
                            },
                            enabled = !pending,
                        )
                        Button(
                            onClick = { deleteReminder(reminder) },
                            enabled = !pending,
                            shape = RoundedCornerShape(percent = 50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.ShopPurpleTop,
                                contentColor = PixelColors.Cream,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(PixelSpacing.ButtonHeight),
                        ) {
                            Text(text = "Borrar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item(key = "health-estado") {
            Surface(
                color = PixelColors.CardWhite,
                border = BorderStroke(1.5.dp, Color(0xFFE4DCF8)),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Health Connect",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    val neededHealthKinds = missions
                        .map { it.mission }
                        .filter { it.verifyType == VerifyType.HEALTH_CONNECT }
                        .map { it.healthKind }
                        .toSet()
                    val missingHealthKinds = neededHealthKinds - healthUiState.grantedKinds
                    Text(
                        text = when {
                            !healthUiState.sdkAvailable ->
                                "Health Connect no disponible"
                            neededHealthKinds.isNotEmpty() && missingHealthKinds.isEmpty() ->
                                "Health Connect: permiso concedido"
                            healthUiState.grantedKinds.isNotEmpty() -> {
                                val falta = missingHealthKinds.joinToString(", ") { kind ->
                                    if (kind == HealthKind.STEPS) "Pasos" else "Ejercicio"
                                }
                                if (falta.isBlank()) {
                                    "Health Connect: permiso concedido"
                                } else {
                                    "Health Connect: permiso parcial (falta: $falta)"
                                }
                            }
                            else ->
                                "Health Connect: sin permiso"
                        },
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = PixelColors.WoodDark,
                    )
                    if (!healthUiState.sdkAvailable) {
                        Text(
                            text = "Instala Health Connect desde Play Store " +
                                "para verificar esta misión",
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = PixelColors.WoodDark,
                        )
                    }
                    if (healthUiState.sdkAvailable && missingHealthKinds.isNotEmpty()) {
                        ConfigActionButton(
                            text = "Conceder permiso",
                            enabled = !pending,
                            containerColor = PixelColors.GoldAction,
                            contentColor = PixelColors.Ink,
                            onClick = { requestMissingHealthPermissions() },
                        )
                    }
                }
            }
        }

        // --- Misión de resurrección ------------------------------------
        item(key = "resurreccion-header") {
            SectionTitle(text = "Misión de resurrección")
        }
        item(key = "resurreccion-form") {
            Surface(
                color = PixelColors.CardWhite,
                border = BorderStroke(1.5.dp, Color(0xFFE4DCF8)),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    // Etiquetas con el mismo gap (8 dp) sobre su campo.
                    verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                ) {
                    // Título fijo sobre el campo (sin etiqueta flotante: al
                    // sincronizar el valor desde el flujo, la etiqueta
                    // animada se solapaba con el texto en las capturas).
                    Text(
                        text = "Nombre de la misión",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    OutlinedTextField(
                        value = resurrectionName,
                        onValueChange = {
                            if (it.length <= 45) {
                                resurrectionName = it
                                resurrectionDirty = true
                            }
                        },
                        singleLine = true,
                        enabled = !pending,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PixelColors.ShopPurpleTop,
                            unfocusedBorderColor = Color(0xFFCBBFE8),
                            focusedContainerColor = PixelColors.CardWhite,
                            unfocusedContainerColor = PixelColors.CardWhite,
                            cursorColor = PixelColors.ShopPurpleTop,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PixelSpacing.FieldHeight),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Etiqueta en una sola línea con ancho fijo; el
                        // stepper queda alineado a la derecha en la misma fila.
                        Text(
                            text = "Objetivo",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Ink,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(96.dp),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        StepperButton(
                            text = "-",
                            enabled = !pending && resurrectionTarget > 1,
                            onClick = {
                                if (resurrectionTarget > 1) {
                                    resurrectionTarget--
                                    resurrectionDirty = true
                                }
                            },
                        )
                        Text(
                            text = resurrectionTarget.toString(),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Ink,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.size(width = 52.dp, height = 28.dp),
                        )
                        StepperButton(
                            text = "+",
                            enabled = !pending && resurrectionTarget < 999,
                            onClick = {
                                if (resurrectionTarget < 999) {
                                    resurrectionTarget++
                                    resurrectionDirty = true
                                }
                            },
                        )
                    }
                    Text(
                        text = "Progreso actual: ${resurrection.currentQty} de ${resurrection.targetQty}",
                        fontSize = 14.sp,
                        color = PixelColors.WoodDark,
                    )
                    ConfigActionButton(
                        text = "Guardar",
                        enabled = !pending && resurrectionName.isNotBlank(),
                        containerColor = PixelColors.GreenAction,
                        contentColor = PixelColors.Cream,
                        onClick = { saveResurrection() },
                    )
                }
            }
        }
    }

    val missionBeingEdited = editingMission
    if (missionBeingEdited != null) {
        NewMissionDialog(
            onDismiss = { editingMission = null },
            punishmentDefs = punishmentDefs,
            initialName = missionBeingEdited.name,
            initialIconKey = missionBeingEdited.iconKey,
            initialFrequency = missionBeingEdited.frequency,
            initialTargetQty = missionBeingEdited.targetQty,
            initialPunishmentId = missionBeingEdited.punishmentId,
            initialVerifyType = missionBeingEdited.verifyType,
            initialTimerMinutes = missionBeingEdited.timerMinutes,
            initialHealthKind = missionBeingEdited.healthKind,
            editingMissionId = missionBeingEdited.id,
            onUpdate = { name, iconKey, frequency, targetQty, punishmentId,
                         verifyType, timerMinutes, healthKind ->
                repository.updateMission(
                    id = missionBeingEdited.id,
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
            onSavedUpdated = { scheduling ->
                editingMission = null
                showScheduling(
                    scheduling,
                    appliedText = "Misión actualizada.",
                    scheduledText = "Edición programada: se aplicará el martes",
                )
            },
            onError = { message ->
                // El diálogo muestra el mensaje tal cual; queda también en
                // la pantalla de Configuración al cerrarlo.
                errorMessage = message
            },
        )
    }

    val blackItemBeingEdited = editingBlackItem
    if (blackItemBeingEdited != null) {
        EditBlackItemDialog(
            def = blackItemBeingEdited,
            onDismiss = { editingBlackItem = null },
            onUpdate = { name, iconKey, priceCoins, limitType ->
                repository.updateBlackItem(
                    id = blackItemBeingEdited.id,
                    name = name,
                    iconKey = iconKey,
                    priceCoins = priceCoins,
                    limitType = limitType,
                )
            },
            onSavedUpdated = { scheduling ->
                editingBlackItem = null
                showScheduling(
                    scheduling,
                    appliedText = "Capricho actualizado.",
                    scheduledText = "Edición del capricho programada: se aplicará el martes",
                )
            },
            onError = { message ->
                // El diálogo muestra el mensaje tal cual; queda también en
                // la pantalla de Configuración al cerrarlo.
                errorMessage = message
            },
        )
    }

    if (showAddReminder) {
        AddReminderDialog(
            missions = missions.map { it.mission },
            requestNotificationsOnSave = reminders.none { it.enabled },
            onDismiss = { showAddReminder = false },
            onSave = { missionId, timeMinutesOfDay ->
                repository.addReminder(missionId, timeMinutesOfDay)
            },
            onSaved = {
                showAddReminder = false
                errorMessage = null
                infoMessage = "Recordatorio añadido."
            },
            onError = { message ->
                // El diálogo muestra el mensaje tal cual; queda también en
                // la pantalla de Configuración al cerrarlo.
                errorMessage = message
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = PixelColors.ShopPurpleDark,
        // Ritmo uniforme en todas las secciones: 24 dp sobre el título
        // (10 del arreglo vertical de la lista + 14 aquí) y 10 dp debajo
        // (los del arreglo vertical hasta el siguiente elemento).
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = PixelSpacing.SectionTitleTopExtra),
    )
}

@Composable
private fun MessageSurface(
    text: String,
    borderColor: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
) {
    Surface(
        color = PixelColors.CardWhite,
        border = BorderStroke(2.dp, borderColor),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = textColor,
            modifier = Modifier.padding(10.dp),
        )
    }
}

@Composable
private fun ConfigActionButton(
    text: String,
    enabled: Boolean,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(percent = 50),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = PixelColors.DisabledBg,
            disabledContentColor = PixelColors.DisabledInk,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(PixelSpacing.ButtonHeight),
    ) {
        Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** Texto exacto del límite de un capricho: «1 por semana» o «1 por mes». */
private fun blackLimitLabel(limitType: BlackLimitType): String = when (limitType) {
    BlackLimitType.WEEKLY -> "1 por semana"
    BlackLimitType.MONTHLY -> "1 por mes"
}

/** Selector de límite del capricho: dos opciones a ancho repartido. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlackLimitSelector(
    limitType: BlackLimitType,
    enabled: Boolean,
    onSelect: (BlackLimitType) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            BlackLimitType.WEEKLY to "1 por semana",
            BlackLimitType.MONTHLY to "1 por mes",
        ).forEach { (option, label) ->
            FilterChip(
                selected = limitType == option,
                onClick = { onSelect(option) },
                enabled = enabled,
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
                    containerColor = PixelColors.CardWhite,
                    labelColor = PixelColors.WoodDark,
                    selectedContainerColor = PixelColors.GoldAction,
                    selectedLabelColor = PixelColors.Ink,
                    disabledContainerColor = PixelColors.DisabledBg,
                    disabledSelectedContainerColor = PixelColors.DisabledBg,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            )
        }
    }
}

/** Selector de icono del catálogo de misiones en rejilla de 2 columnas. */
@Composable
private fun BlackIconGrid(
    iconKey: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MissionIconCatalog.chunked(2).forEach { rowIcons ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowIcons.forEach { icon ->
                    val selected = iconKey == icon.key
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (selected) Color(0xFFFFE8B3) else PixelColors.CardWhite,
                                RoundedCornerShape(16.dp),
                            )
                            .border(
                                width = if (selected) 3.dp else 1.5.dp,
                                color = if (selected) {
                                    PixelColors.CoinDark
                                } else {
                                    Color(0xFFE4DCF8)
                                },
                                shape = RoundedCornerShape(16.dp),
                            )
                            .selectable(
                                selected = selected,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onSelect(icon.key) },
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PixelMissionIcon(
                            iconKey = icon.key,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = icon.label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Ink,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
                if (rowIcons.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Hora de un recordatorio en formato «HH:mm» desde sus minutos del día. */
private fun reminderTimeLabel(timeMinutesOfDay: Int): String {
    val minutes = timeMinutesOfDay.coerceIn(0, 23 * 60 + 59)
    return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)
}

/**
 * Diálogo «Nuevo recordatorio» (Fase 4): selector de misión con chips
 * «General» más las misiones actuales y un [TimePicker] de Material 3
 * (hora por defecto: la actual al abrir el diálogo). Al guardar el
 * primero se pide el permiso de notificaciones antes de añadirlo; si se
 * deniega, el recordatorio se guarda igual y la nota visible lo explica.
 * Los errores del repositorio se muestran tal cual en el diálogo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderDialog(
    missions: List<Mission>,
    requestNotificationsOnSave: Boolean,
    onDismiss: () -> Unit,
    onSave: suspend (missionId: Long?, timeMinutesOfDay: Int) -> Long,
    onSaved: () -> Unit,
    onError: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var selectedMissionId by remember { mutableStateOf<Long?>(null) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val initialTime = remember { LocalTime.now() }
    val timePickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true,
    )
    val ensureNotificationsPermission = rememberEnsureNotificationsPermission()

    fun save() {
        if (saving) return
        val missionId = selectedMissionId
        val timeMinutesOfDay = timePickerState.hour * 60 + timePickerState.minute
        fun launchSave() {
            saving = true
            errorMessage = null
            scope.launch {
                try {
                    onSave(missionId, timeMinutesOfDay)
                    onSaved()
                    onDismiss()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Mensaje del repositorio tal cual (en español).
                    val message = e.message?.takeIf { it.isNotBlank() }
                        ?: "No se pudo guardar el recordatorio. Inténtalo de nuevo."
                    errorMessage = message
                    onError(message)
                } finally {
                    saving = false
                }
            }
        }
        if (requestNotificationsOnSave) {
            ensureNotificationsPermission { launchSave() }
        } else {
            launchSave()
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = PixelColors.CardWhite,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Nuevo recordatorio",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                Text(
                    text = "Misión",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReminderMissionChip(
                        label = "General",
                        selected = selectedMissionId == null,
                        enabled = !saving,
                        onClick = { selectedMissionId = null },
                    )
                    missions.forEach { mission ->
                        ReminderMissionChip(
                            label = mission.name,
                            selected = selectedMissionId == mission.id,
                            enabled = !saving,
                            onClick = { selectedMissionId = mission.id },
                        )
                    }
                }
                Text(
                    text = "Hora",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timePickerState)
                }
                Text(
                    text = "Si deniegas el permiso de notificaciones, los avisos no sonarán.",
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = PixelColors.WoodDark,
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        color = PixelColors.ErrorRed,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { save() },
                enabled = !saving,
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.GreenAction,
                    contentColor = PixelColors.Cream,
                    disabledContainerColor = PixelColors.DisabledBg,
                    disabledContentColor = PixelColors.DisabledInk,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(
                    text = if (saving) "Guardando..." else "Guardar recordatorio",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { if (!saving) onDismiss() },
                enabled = !saving,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(
                    text = "Cancelar",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.WoodDark,
                )
            }
        },
    )
}

/** Chip a ancho completo del selector de misión del recordatorio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderMissionChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        shape = RoundedCornerShape(percent = 50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = PixelColors.CardWhite,
            labelColor = PixelColors.WoodDark,
            selectedContainerColor = PixelColors.GoldAction,
            selectedLabelColor = PixelColors.Ink,
            disabledContainerColor = PixelColors.DisabledBg,
            disabledSelectedContainerColor = PixelColors.DisabledBg,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    )
}

/**
 * Diálogo «Editar capricho» con los mismos campos que el formulario inline.
 * Los errores del repositorio (p. ej. el gating de lunes) se muestran tal
 * cual en el diálogo y se avisan con [onError], sin sustituirlos por un
 * genérico (solo si el mensaje viniera vacío se usa un texto de reserva).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditBlackItemDialog(
    def: BlackItemDef,
    onDismiss: () -> Unit,
    onUpdate: suspend (name: String, iconKey: String, priceCoins: Int, limitType: BlackLimitType) -> ChangeScheduling,
    onSavedUpdated: (ChangeScheduling) -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(def.id) { mutableStateOf(def.name) }
    var priceText by remember(def.id) { mutableStateOf(def.priceCoins.toString()) }
    var limitType by remember(def.id) { mutableStateOf(def.limitType) }
    var iconKey by remember(def.id) { mutableStateOf(def.iconKey) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val price = priceText.trim().toIntOrNull()
    val priceValid = price != null && price >= 1

    fun save() {
        val cleanName = name.trim()
        val cleanPrice = price
        if (saving || cleanName.isEmpty() || cleanPrice == null || cleanPrice < 1) return
        saving = true
        errorMessage = null
        scope.launch {
            try {
                val scheduling = onUpdate(cleanName, iconKey, cleanPrice, limitType)
                onSavedUpdated(scheduling)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mensaje del repositorio tal cual (en español), sin genérico.
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo guardar el capricho. Inténtalo de nuevo."
                errorMessage = message
                onError(message)
            } finally {
                saving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = PixelColors.CardWhite,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Editar capricho",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                // Etiquetas con el mismo gap (8 dp) sobre su campo.
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                Text(
                    text = "Nombre del capricho",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    placeholder = { Text(text = "Ej.: Hamburguesa", fontSize = 14.sp) },
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PixelColors.ShopPurpleTop,
                        unfocusedBorderColor = Color(0xFFCBBFE8),
                        focusedContainerColor = PixelColors.CardWhite,
                        unfocusedContainerColor = PixelColors.CardWhite,
                        disabledContainerColor = PixelColors.DisabledBg,
                        cursorColor = PixelColors.ShopPurpleTop,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.FieldHeight),
                )
                Text(
                    text = "Precio en monedas",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { if (it.length <= 9) priceText = it },
                    placeholder = { Text(text = "Ej.: 5", fontSize = 14.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PixelColors.ShopPurpleTop,
                        unfocusedBorderColor = Color(0xFFCBBFE8),
                        focusedContainerColor = PixelColors.CardWhite,
                        unfocusedContainerColor = PixelColors.CardWhite,
                        disabledContainerColor = PixelColors.DisabledBg,
                        cursorColor = PixelColors.ShopPurpleTop,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PixelSpacing.FieldHeight),
                )
                Text(
                    text = "Límite",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                BlackLimitSelector(
                    limitType = limitType,
                    enabled = !saving,
                    onSelect = { limitType = it },
                )
                Text(
                    text = "Icono",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                BlackIconGrid(
                    iconKey = iconKey,
                    enabled = !saving,
                    onSelect = { iconKey = it },
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        color = PixelColors.ErrorRed,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { save() },
                enabled = name.isNotBlank() && priceValid && !saving,
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.GreenAction,
                    contentColor = PixelColors.Cream,
                    disabledContainerColor = PixelColors.DisabledBg,
                    disabledContentColor = PixelColors.DisabledInk,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(
                    text = "Guardar capricho",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { if (!saving) onDismiss() },
                enabled = !saving,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(
                    text = "Cancelar",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.WoodDark,
                )
            }
        },
    )
}
