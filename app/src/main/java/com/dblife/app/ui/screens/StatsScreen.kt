package com.dblife.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.domain.GameRepository
import com.dblife.app.domain.MissionStatistics
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import com.dblife.app.ui.components.PixelBackground
import com.dblife.app.ui.components.PixelScene
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelGlassColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.PixelPrimaryButton

/**
 * Estadísticas por misión (Fase 5): se abre desde Inicio, junto a
 * Configuración, y vuelve con «Volver» (el Atrás del sistema lo gestiona la
 * shell como en Configuración).
 *
 * Tarjeta por misión desde `statistics()` del repositorio: nombre,
 * frecuencia en español, «Completadas: N», «Racha: X periodos (mejor Y)»
 * (1 periodo en singular) y, si hay, «Último: <periodKey>». Sin misiones:
 * «Todavía no tienes misiones.».
 */
@Composable
fun StatsScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var statistics by remember { mutableStateOf<List<MissionStatistics>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            statistics = repository.statistics()
            errorMessage = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = e.message?.takeIf { it.isNotBlank() }
                ?: "No se pudieron cargar las estadísticas."
        } finally {
            loaded = true
        }
    }

    // Escena PLAZA atenuada con velo medio («Aldea viva»): las tarjetas de
    // cristal van sobre la escena velada sin perder legibilidad.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pixelScreenColor()),
    ) {
        PixelBackground(
            scene = PixelScene.PLAZA,
            veilAlpha = 0.5f,
            modifier = Modifier.fillMaxSize(),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = PixelSpacing.ScreenMargin,
            end = PixelSpacing.ScreenMargin,
            top = PixelSpacing.StepLarge,
            bottom = PixelSpacing.ScrollEndPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
    ) {
        item(key = "header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Estadísticas",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = pixelPrimaryText(),
                    modifier = Modifier.weight(1f),
                )
                PixelPrimaryButton(
                    text = "Volver",
                    onClick = onBack,
                    modifier = Modifier.height(PixelSpacing.ButtonHeight),
                )
            }
        }

        if (errorMessage != null) {
            item(key = "error") {
                Surface(
                    color = pixelGlassColor(),
                    border = BorderStroke(2.dp, pixelErrorText()),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = pixelCardElevation(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = pixelErrorText(),
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }

        if (loaded && statistics.isEmpty() && errorMessage == null) {
            item(key = "empty") {
                Text(
                    text = "Todavía no tienes misiones.",
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = pixelSecondaryText(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        items(
            items = statistics,
            key = { "stat-${it.missionId}" },
        ) { stat ->
            MissionStatisticsCard(stat = stat)
        }
        }
    }
}

@Composable
private fun MissionStatisticsCard(stat: MissionStatistics) {
    Surface(
        color = pixelGlassColor(),
        border = pixelSubtleBorder(),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = pixelCardElevation(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(PixelSpacing.StepLarge),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stat.missionName,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pixelPrimaryText(),
            )
            Text(
                text = "Frecuencia: ${frequencyLabelLower(stat.frequency)}",
                fontSize = 14.sp,
                color = pixelSecondaryText(),
            )
            Text(
                text = "Completadas: ${stat.totalCompletions}",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pixelGreenText(),
            )
            val streakLabel = if (stat.currentStreakPeriods == 1) {
                "1 periodo"
            } else {
                "${stat.currentStreakPeriods} periodos"
            }
            Text(
                text = "Racha: $streakLabel (mejor ${stat.bestStreakPeriods})",
                fontSize = 15.sp,
                color = pixelSecondaryText(),
            )
            if (stat.lastCompletedPeriodKey != null) {
                Text(
                    text = "Último: ${stat.lastCompletedPeriodKey}",
                    fontSize = 14.sp,
                    color = pixelSecondaryText(),
                )
            }
        }
    }
}
