package com.dblife.app.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.domain.ChangeScheduling
import com.dblife.app.domain.HealthKind
import com.dblife.app.domain.MissionCreateResult
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.domain.PunishmentDef
import com.dblife.app.domain.VerifyType
import com.dblife.app.ui.components.MissionIconCatalog
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Formulario de misión, reutilizable para crear y para editar.
 *
 * - Crear (`editingMissionId == null`): título «Nueva misión» y [onCreate]
 *   devuelve el [MissionCreateResult] del repositorio (el llamante decide
 *   el aviso de programación vía [onSavedCreated]).
 * - Editar (`editingMissionId != null`): título «Editar misión», valores
 *   iniciales y [onUpdate] devuelve el [ChangeScheduling] (el llamante
 *   muestra si se aplicó ya o quedó para el martes vía [onSavedUpdated]).
 *
 * Selector «Reto si falla»: «Primero de la lista» (null) más una opción por
 * cada [PunishmentDef] recibido; sin retos se muestra la pista
 * «Añade retos en Configuración».
 *
 * Selector «Cómo se comprueba» (Fase 4): «Manual» conserva el stepper
 * «Objetivo»; «Temporizador» añade el campo numérico «Duración
 * (minutos)» (defecto 25, inválido si está vacío o por debajo de 1, lo
 * que deshabilita Guardar y muestra el error en español); «Health
 * Connect» ofrece los chips «Pasos»/«Ejercicio» (defecto Pasos) y el
 * objetivo pasa a campo numérico libre («Objetivo (pasos)» con defecto
 * 10000 u «Objetivo (minutos)» con defecto 30 al cambiar de chip si el
 * usuario no lo ha tocado; válido desde 1). Al guardar se pasan al
 * repositorio el [VerifyType], los minutos y el [HealthKind] reales
 * (en edición, los iniciales de la misión llegan por parámetro).
 *
 * Los errores del repositorio (p. ej. el gating de lunes) se muestran tal
 * cual en el diálogo y se avisan con [onError], sin sustituirlos por un
 * genérico (solo si el mensaje viniera vacío se usa un texto de reserva).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMissionDialog(
    onDismiss: () -> Unit,
    punishmentDefs: List<PunishmentDef> = emptyList(),
    initialName: String = "",
    initialIconKey: String = MissionIconCatalog.first().key,
    initialFrequency: MissionFrequency = MissionFrequency.DAILY,
    initialTargetQty: Int = 1,
    initialPunishmentId: Long? = null,
    initialVerifyType: VerifyType = VerifyType.MANUAL,
    initialTimerMinutes: Int = 0,
    initialHealthKind: HealthKind = HealthKind.STEPS,
    editingMissionId: Long? = null,
    onCreate: (suspend (name: String, iconKey: String, frequency: MissionFrequency, targetQty: Int, punishmentId: Long?, verifyType: VerifyType, timerMinutes: Int, healthKind: HealthKind) -> MissionCreateResult)? = null,
    onUpdate: (suspend (name: String, iconKey: String, frequency: MissionFrequency, targetQty: Int, punishmentId: Long?, verifyType: VerifyType, timerMinutes: Int, healthKind: HealthKind) -> ChangeScheduling)? = null,
    onSavedCreated: (MissionCreateResult) -> Unit = {},
    onSavedUpdated: (ChangeScheduling) -> Unit = {},
    onError: (String) -> Unit = {},
) {
    val isEditing = editingMissionId != null
    val scope = rememberCoroutineScope()
    var name by remember(editingMissionId, initialName) { mutableStateOf(initialName) }
    var frequency by remember(editingMissionId, initialFrequency) {
        mutableStateOf(initialFrequency)
    }
    var targetQty by remember(editingMissionId, initialTargetQty) {
        mutableIntStateOf(initialTargetQty.coerceAtLeast(1))
    }
    var iconKey by remember(editingMissionId, initialIconKey) { mutableStateOf(initialIconKey) }
    var punishmentId by remember(editingMissionId, initialPunishmentId) {
        mutableStateOf(initialPunishmentId)
    }
    var verifyType by remember(editingMissionId, initialVerifyType) {
        mutableStateOf(initialVerifyType)
    }
    var healthKind by remember(editingMissionId, initialHealthKind) {
        mutableStateOf(initialHealthKind)
    }
    // Duración del temporizador como texto: vacío o < 1 es inválido.
    // Defecto 25 al crear; al editar una misión TIMER, su duración real.
    var timerText by remember(editingMissionId, initialTimerMinutes, initialVerifyType) {
        mutableStateOf(
            if (initialVerifyType == VerifyType.TIMER && initialTimerMinutes >= 1) {
                initialTimerMinutes.toString()
            } else {
                "25"
            },
        )
    }
    // Objetivo de salud como texto libre: al editar una HEALTH es el
    // objetivo real; al crear (o al llegar desde otro tipo) nace con el
    // defecto del chip elegido y solo se conserva tal cual si el
    // usuario lo ha tocado (healthTargetTouched).
    var healthTargetText by remember(
        editingMissionId,
        initialVerifyType,
        initialHealthKind,
        initialTargetQty,
    ) {
        mutableStateOf(
            if (initialVerifyType == VerifyType.HEALTH_CONNECT) {
                initialTargetQty.coerceAtLeast(1).toString()
            } else {
                healthTargetDefaultFor(initialHealthKind).toString()
            },
        )
    }
    var healthTargetTouched by remember(editingMissionId, initialVerifyType, initialHealthKind) {
        mutableStateOf(false)
    }
    val timerValue = timerText.trim().toIntOrNull()
    val timerValid = verifyType != VerifyType.TIMER ||
        (timerValue != null && timerValue >= 1)
    val healthValue = healthTargetText.trim().toIntOrNull()
    val healthValid = verifyType != VerifyType.HEALTH_CONNECT ||
        (healthValue != null && healthValue >= 1)
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun selectVerifyType(option: VerifyType) {
        if (option == verifyType) return
        verifyType = option
        // Al llegar a Health sin haber tocado el objetivo, se ofrece el
        // defecto del chip de salud vigente (10000 pasos / 30 minutos).
        if (option == VerifyType.HEALTH_CONNECT && !healthTargetTouched) {
            healthTargetText = healthTargetDefaultFor(healthKind).toString()
        }
    }

    fun selectHealthKind(option: HealthKind) {
        if (option == healthKind) return
        healthKind = option
        // Sin tocar el objetivo, el campo toma el defecto del chip nuevo.
        if (!healthTargetTouched) {
            healthTargetText = healthTargetDefaultFor(option).toString()
        }
    }

    fun save() {
        val cleanName = name.trim()
        if (saving) return
        if (cleanName.isEmpty()) {
            errorMessage = "Escribe un nombre para la misión."
            return
        }
        if (!timerValid || !healthValid) return
        // Valores reales por tipo: el temporizador conserva su objetivo
        // de repeticiones (stepper) y su duración; la de salud, el
        // objetivo numérico libre y su chip; la manual, el stepper.
        val effectiveTargetQty = when (verifyType) {
            VerifyType.HEALTH_CONNECT -> healthValue ?: 1
            else -> targetQty
        }
        val effectiveTimerMinutes = when (verifyType) {
            VerifyType.TIMER -> timerValue ?: 25
            else -> 0
        }
        val effectiveHealthKind = when (verifyType) {
            VerifyType.HEALTH_CONNECT -> healthKind
            else -> HealthKind.STEPS
        }
        saving = true
        errorMessage = null
        scope.launch {
            try {
                if (isEditing) {
                    val scheduling = onUpdate?.invoke(
                        cleanName,
                        iconKey,
                        frequency,
                        effectiveTargetQty,
                        punishmentId,
                        verifyType,
                        effectiveTimerMinutes,
                        effectiveHealthKind,
                    ) ?: ChangeScheduling.APPLIED_IMMEDIATELY
                    onSavedUpdated(scheduling)
                } else {
                    val result = onCreate?.invoke(
                        cleanName,
                        iconKey,
                        frequency,
                        effectiveTargetQty,
                        punishmentId,
                        verifyType,
                        effectiveTimerMinutes,
                        effectiveHealthKind,
                    ) ?: MissionCreateResult(missionId = null, scheduledTuesday = false)
                    onSavedCreated(result)
                }
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mensaje del repositorio tal cual (en español), sin genérico.
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?: "No se pudo guardar la misión. Inténtalo de nuevo."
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
                text = if (isEditing) "Editar misión" else "Nueva misión",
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
                // Etiquetas con el mismo gap (8 dp) sobre su control.
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 45) name = it },
                    label = { Text(text = "Nombre de la misión", fontSize = 14.sp) },
                    placeholder = { Text(text = "Ej.: Beber un vaso de agua", fontSize = 14.sp) },
                    singleLine = true,
                    enabled = !saving,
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

                Text(
                    text = "Frecuencia",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                // Filas a ancho completo: los chips en fila partían
                // «Semanal»/«Mensual» a 411 dp.
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val options = listOf(
                        MissionFrequency.DAILY to "Diaria",
                        MissionFrequency.WEEKLY to "Semanal",
                        MissionFrequency.MONTHLY to "Mensual",
                    )
                    options.forEach { (option, label) ->
                        FilterChip(
                            selected = frequency == option,
                            onClick = { frequency = option },
                            enabled = !saving,
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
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
                }

                Text(
                    text = "Cómo se comprueba",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                // Filas a ancho completo como el selector de frecuencia:
                // «Health Connect» cabe en una línea a 411 dp.
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val verifyOptions = listOf(
                        VerifyType.MANUAL to "Manual",
                        VerifyType.TIMER to "Temporizador",
                        VerifyType.HEALTH_CONNECT to "Health Connect",
                    )
                    verifyOptions.forEach { (option, label) ->
                        FilterChip(
                            selected = verifyType == option,
                            onClick = { selectVerifyType(option) },
                            enabled = !saving,
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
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
                }

                if (verifyType == VerifyType.TIMER) {
                    Text(
                        text = "Duración (minutos)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    OutlinedTextField(
                        value = timerText,
                        onValueChange = { newText ->
                            if (newText.all { it.isDigit() } && newText.length <= 9) {
                                timerText = newText
                            }
                        },
                        placeholder = { Text(text = "Ej.: 25", fontSize = 14.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = !saving,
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
                    if (!timerValid) {
                        Text(
                            text = "Escribe una duración de al menos 1 minuto.",
                            fontSize = 14.sp,
                            color = PixelColors.ErrorRed,
                        )
                    }
                }

                if (verifyType == VerifyType.HEALTH_CONNECT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            HealthKind.STEPS to "Pasos",
                            HealthKind.EXERCISE to "Ejercicio",
                        ).forEach { (option, label) ->
                            FilterChip(
                                selected = healthKind == option,
                                onClick = { selectHealthKind(option) },
                                enabled = !saving,
                                label = {
                                    Text(
                                        text = label,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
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
                    Text(
                        text = if (healthKind == HealthKind.STEPS) {
                            "Objetivo (pasos)"
                        } else {
                            "Objetivo (minutos)"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                    )
                    OutlinedTextField(
                        value = healthTargetText,
                        onValueChange = { newText ->
                            if (newText.all { it.isDigit() } && newText.length <= 9) {
                                healthTargetText = newText
                                healthTargetTouched = true
                            }
                        },
                        placeholder = {
                            Text(
                                text = healthTargetDefaultFor(healthKind).toString(),
                                fontSize = 14.sp,
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = !saving,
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
                    if (!healthValid) {
                        Text(
                            text = if (healthKind == HealthKind.STEPS) {
                                "Escribe un objetivo de pasos de al menos 1."
                            } else {
                                "Escribe un objetivo de minutos de al menos 1."
                            },
                            fontSize = 14.sp,
                            color = PixelColors.ErrorRed,
                        )
                    }
                }

                if (verifyType != VerifyType.HEALTH_CONNECT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
                ) {
                    // «Objetivo» en UNA sola línea: ancho fijo para la
                    // etiqueta (ya no parte en dos) y el stepper
                    // (− valor +) alineado a la derecha en la misma fila.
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
                        enabled = !saving && targetQty > 1,
                        onClick = { if (targetQty > 1) targetQty-- },
                    )
                    Text(
                        text = targetQty.toString(),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.size(width = 52.dp, height = 28.dp),
                    )
                    StepperButton(
                        text = "+",
                        enabled = !saving && targetQty < 999,
                        onClick = { if (targetQty < 999) targetQty++ },
                    )
                }
                }

                Text(
                    text = "Icono",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                // Rejilla de 2 columnas: con 4 se truncaban «Corazón»/«Estrella».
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
                                        enabled = !saving,
                                        role = Role.RadioButton,
                                        onClick = { iconKey = icon.key },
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
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (rowIcons.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                Text(
                    text = "Reto si falla",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PunishmentOptionRow(
                        label = "Primero de la lista",
                        selected = punishmentId == null,
                        enabled = !saving,
                        onClick = { punishmentId = null },
                    )
                    punishmentDefs.forEach { def ->
                        PunishmentOptionRow(
                            label = def.name,
                            selected = punishmentId == def.id,
                            enabled = !saving,
                            onClick = { punishmentId = def.id },
                        )
                    }
                    if (punishmentDefs.isEmpty()) {
                        Text(
                            text = "Añade retos en Configuración",
                            fontSize = 14.sp,
                            color = PixelColors.WoodDark,
                        )
                    }
                }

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
                enabled = name.isNotBlank() && timerValid && healthValid && !saving,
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
                    text = if (saving) "Guardando..." else "Guardar",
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

/** Objetivo por defecto de una misión de salud: 10000 pasos o 30 minutos. */
private fun healthTargetDefaultFor(kind: HealthKind): Int = when (kind) {
    HealthKind.STEPS -> 10_000
    HealthKind.EXERCISE -> 30
}

/** Fila seleccionable a ancho completo del selector «Reto si falla». */
@Composable
private fun PunishmentOptionRow(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) Color(0xFFFFE8B3) else PixelColors.CardWhite,
                RoundedCornerShape(16.dp),
            )
            .border(
                width = if (selected) 3.dp else 1.5.dp,
                color = if (selected) PixelColors.CoinDark else Color(0xFFE4DCF8),
                shape = RoundedCornerShape(16.dp),
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = PixelColors.Ink,
        )
    }
}

/** Botón +/- pixel reutilizado por el formulario y por Configuración. */
@Composable
internal fun StepperButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(percent = 50),
        colors = ButtonDefaults.buttonColors(
            containerColor = PixelColors.ShopPurpleTop,
            contentColor = PixelColors.Cream,
            disabledContainerColor = PixelColors.DisabledBg,
            disabledContentColor = PixelColors.DisabledInk,
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        modifier = Modifier.size(
            width = PixelSpacing.ButtonHeight,
            height = PixelSpacing.ButtonHeight,
        ),
    ) {
        Text(text = text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}
