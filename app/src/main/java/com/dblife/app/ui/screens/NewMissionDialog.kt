package com.dblife.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.domain.MissionFrequency
import com.dblife.app.ui.components.MissionIconCatalog
import com.dblife.app.ui.components.PixelMissionIcon
import com.dblife.app.ui.theme.PixelColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Formulario «Nueva misión»: nombre (obligatorio), frecuencia por chips,
 * objetivo con stepper (mínimo 1) y selector del catálogo cerrado de iconos.
 * Al Guardar llama a [onCreate] (suspend, repositorio) y cierra si va bien.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMissionDialog(
    onDismiss: () -> Unit,
    onCreate: suspend (name: String, iconKey: String, frequency: MissionFrequency, targetQty: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var frequency by rememberSaveable { mutableStateOf(MissionFrequency.DAILY) }
    var targetQty by rememberSaveable { mutableIntStateOf(1) }
    var iconKey by rememberSaveable { mutableStateOf(MissionIconCatalog.first().key) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun save() {
        val cleanName = name.trim()
        if (saving) return
        if (cleanName.isEmpty()) {
            errorMessage = "Escribe un nombre para la misión."
            return
        }
        saving = true
        errorMessage = null
        scope.launch {
            try {
                onCreate(cleanName, iconKey, frequency, targetQty)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = "No se pudo crear la misión. Inténtalo de nuevo."
            } finally {
                saving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = PixelColors.Parchment,
        shape = RectangleShape,
        title = {
            Text(
                text = "Nueva misión",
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 45) name = it },
                    label = { Text(text = "Nombre de la misión", fontSize = 14.sp) },
                    placeholder = { Text(text = "Ej.: Beber un vaso de agua", fontSize = 14.sp) },
                    singleLine = true,
                    enabled = !saving,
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

                Text(
                    text = "Frecuencia",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            shape = RectangleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PixelColors.CardBg,
                                labelColor = PixelColors.WoodDark,
                                selectedContainerColor = PixelColors.GoldAction,
                                selectedLabelColor = PixelColors.Ink,
                                disabledContainerColor = PixelColors.DisabledBg,
                                disabledSelectedContainerColor = PixelColors.DisabledBg,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Objetivo",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PixelColors.Ink,
                        modifier = Modifier.weight(1f),
                    )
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

                Text(
                    text = "Icono",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.Ink,
                )
                MissionIconCatalog.chunked(4).forEach { rowIcons ->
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
                                        if (selected) Color(0xFFFFE8B3) else PixelColors.CardBg,
                                    )
                                    .border(
                                        width = if (selected) 3.dp else 2.dp,
                                        color = if (selected) {
                                            PixelColors.CoinDark
                                        } else {
                                            PixelColors.WoodLight
                                        },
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
                                    modifier = Modifier.size(34.dp),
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
                enabled = name.isNotBlank() && !saving,
                shape = RectangleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.GreenAction,
                    contentColor = PixelColors.Cream,
                    disabledContainerColor = PixelColors.DisabledBg,
                    disabledContentColor = PixelColors.DisabledInk,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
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

@Composable
private fun StepperButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RectangleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = PixelColors.WoodMid,
            contentColor = PixelColors.Cream,
            disabledContainerColor = PixelColors.DisabledBg,
            disabledContentColor = PixelColors.DisabledInk,
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        modifier = Modifier.size(width = 46.dp, height = 44.dp),
    ) {
        Text(text = text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}
