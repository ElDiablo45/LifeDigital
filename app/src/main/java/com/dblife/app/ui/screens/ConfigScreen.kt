package com.dblife.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dblife.app.core.GameConfig
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.Mission
import com.dblife.app.domain.Player
import com.dblife.app.domain.ResurrectionMission
import com.dblife.app.domain.VerifyType
import com.dblife.app.ui.theme.PixelColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Configuración (Fase 2): se abre desde Inicio (no es una pestaña).
 *
 * Secciones: configuración inicial (terminarla activa el bloqueo de lunes),
 * misiones (editar/borrar), retos castigo (añadir/borrar) y misión de
 * resurrección (nombre y objetivo; se conserva el `iconKey` actual).
 *
 * Cada resultado del repositorio se muestra como texto visible:
 * `SCHEDULED_TUESDAY` avisa de que se aplicará el martes y lo aplicado al
 * instante lo confirma. Las `IllegalStateException` de gating se muestran
 * tal cual, en español, sin sustituirlas por un genérico. Mientras hay una
 * operación en curso (`pending` global), los botones están deshabilitados.
 */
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
            .background(PixelColors.Parchment),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PixelColors.WoodMid,
                        contentColor = PixelColors.Cream,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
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
                color = PixelColors.CardBg,
                border = BorderStroke(3.dp, PixelColors.WoodDark),
                shape = RectangleShape,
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
                    color = PixelColors.CardBg,
                    border = BorderStroke(2.dp, PixelColors.WoodMid),
                    shape = RectangleShape,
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
                                shape = RectangleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PixelColors.GoldAction,
                                    contentColor = PixelColors.Ink,
                                    disabledContainerColor = PixelColors.DisabledBg,
                                    disabledContentColor = PixelColors.DisabledInk,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(text = "Editar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { deleteMission(mission) },
                                enabled = !pending,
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newPunishmentName,
                    onValueChange = {
                        if (it.length <= 60) newPunishmentName = it
                    },
                    label = { Text(text = "Nombre del reto castigo", fontSize = 14.sp) },
                    placeholder = { Text(text = "Ej.: Caminar 1 km", fontSize = 14.sp) },
                    singleLine = true,
                    enabled = !pending,
                    shape = RectangleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PixelColors.WoodDark,
                        unfocusedBorderColor = PixelColors.WoodMid,
                        focusedContainerColor = PixelColors.CardBg,
                        unfocusedContainerColor = PixelColors.CardBg,
                        cursorColor = PixelColors.WoodDark,
                    ),
                    modifier = Modifier.fillMaxWidth(),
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
                    color = PixelColors.CardBg,
                    border = BorderStroke(2.dp, PixelColors.WoodMid),
                    shape = RectangleShape,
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
                            shape = RectangleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PixelColors.WoodMid,
                                contentColor = PixelColors.Cream,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledContentColor = PixelColors.DisabledInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(46.dp),
                        ) {
                            Text(text = "Borrar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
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
                color = PixelColors.CardBg,
                border = BorderStroke(3.dp, PixelColors.WoodDark),
                shape = RectangleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        shape = RectangleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PixelColors.WoodDark,
                            unfocusedBorderColor = PixelColors.WoodMid,
                            focusedContainerColor = PixelColors.CardBg,
                            unfocusedContainerColor = PixelColors.CardBg,
                            cursorColor = PixelColors.WoodDark,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Objetivo",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = PixelColors.Ink,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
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
            editingMissionId = missionBeingEdited.id,
            onUpdate = { name, iconKey, frequency, targetQty, punishmentId ->
                repository.updateMission(
                    id = missionBeingEdited.id,
                    name = name,
                    iconKey = iconKey,
                    frequency = frequency,
                    targetQty = targetQty,
                    punishmentId = punishmentId,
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
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = PixelColors.WoodDark,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun MessageSurface(
    text: String,
    borderColor: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
) {
    Surface(
        color = PixelColors.Cream,
        border = BorderStroke(2.dp, borderColor),
        shape = RectangleShape,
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
        shape = RectangleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = PixelColors.DisabledBg,
            disabledContentColor = PixelColors.DisabledInk,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
