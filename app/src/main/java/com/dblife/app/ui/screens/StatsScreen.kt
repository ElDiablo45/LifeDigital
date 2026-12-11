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
                Surface(
                    color = PixelColors.CardWhite,
                    border = BorderStroke(2.dp, PixelColors.ErrorRed),
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = PixelColors.ErrorRed,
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
                    color = PixelColors.WoodDark,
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

@Composable
private fun MissionStatisticsCard(stat: MissionStatistics) {
    Surface(
        color = PixelColors.CardWhite,
        border = BorderStroke(1.5.dp, PixelColors.GoldAction),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(PixelSpacing.StepLarge),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stat.missionName,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
            )
            Text(
                text = "Frecuencia: ${frequencyLabelLower(stat.frequency)}",
                fontSize = 14.sp,
                color = PixelColors.WoodDark,
            )
            Text(
                text = "Completadas: ${stat.totalCompletions}",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.GreenDark,
            )
            val streakLabel = if (stat.currentStreakPeriods == 1) {
                "1 periodo"
            } else {
                "${stat.currentStreakPeriods} periodos"
            }
            Text(
                text = "Racha: $streakLabel (mejor ${stat.bestStreakPeriods})",
                fontSize = 15.sp,
                color = PixelColors.InkSoft,
            )
            if (stat.lastCompletedPeriodKey != null) {
                Text(
                    text = "Último: ${stat.lastCompletedPeriodKey}",
                    fontSize = 14.sp,
                    color = PixelColors.TextMuted,
                )
            }
        }
    }
}
