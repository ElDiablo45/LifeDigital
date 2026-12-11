package com.dblife.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dblife.app.domain.CalendarDay
import com.dblife.app.domain.DayKind
import com.dblife.app.domain.GameRepository
import com.dblife.app.ui.theme.PixelColors
import com.dblife.app.ui.theme.PixelSpacing
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Calendario mensual (Fase 5): se abre desde Inicio, junto a Configuración,
 * y vuelve con «Volver» (el Atrás del sistema lo gestiona la shell como en
 * Configuración).
 *
 * Título «MMMM yyyy» en español, botones «‹»/«›» para cambiar el mes
 * mostrado (estado local, cargando con `calendarMonth` del repositorio) y
 * rejilla Lun–Dom: número por día con color según [DayKind] (PERFECT verde,
 * IMPERFECT rojo suave, NONE neutro, FUTURE gris) y hoy con borde. Cada
 * celda lleva una descripción semántica por tipo de día (p. ej. «Hoy, día
 * 11, perfecto»). Debajo, leyenda breve «Perfecto / Con fallos» y una nota
 * sobre los días de acampada.
 */
@Composable
fun CalendarScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }
    var days by remember { mutableStateOf<List<CalendarDay>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(displayedMonth) {
        try {
            days = repository.calendarMonth(displayedMonth)
            errorMessage = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = e.message?.takeIf { it.isNotBlank() }
                ?: "No se pudo cargar el calendario."
        }
    }

    val today = LocalDate.now()
    val monthTitle = displayedMonth.format(
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "ES")),
    )
    val kindByDate = days.associateBy { it.date }
    val firstDay = displayedMonth.atDay(1)
    // Lunes = 1 … Domingo = 7: el desplazamiento inicial coloca el día 1
    // en su columna Lun–Dom.
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val monthCells: List<LocalDate?> = List(leadingBlanks) { null } +
        (1..displayedMonth.lengthOfMonth()).map { displayedMonth.atDay(it) }
    val weekRows = monthCells.chunked(7)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PixelColors.SoftLavenderBg)
            .verticalScroll(rememberScrollState())
            .padding(
                start = PixelSpacing.ScreenMargin,
                end = PixelSpacing.ScreenMargin,
                top = PixelSpacing.StepLarge,
                bottom = PixelSpacing.ScrollEndPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Calendario",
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
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            ) {
                Text(text = "Volver", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (errorMessage != null) {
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

        // Mes anterior / título / mes siguiente.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.ShopPurpleTop,
                    contentColor = PixelColors.Cream,
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier
                    .size(width = 52.dp, height = PixelSpacing.ButtonHeight)
                    .semantics { contentDescription = "Mes anterior" },
            ) {
                Text(text = "‹", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = monthTitle,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = PixelColors.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                shape = RoundedCornerShape(percent = 50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PixelColors.ShopPurpleTop,
                    contentColor = PixelColors.Cream,
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier
                    .size(width = 52.dp, height = PixelSpacing.ButtonHeight)
                    .semantics { contentDescription = "Mes siguiente" },
            ) {
                Text(text = "›", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Cabecera Lun–Dom.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
        ) {
            listOf("L", "M", "X", "J", "V", "S", "D").forEach { weekday ->
                Text(
                    text = weekday,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PixelColors.WoodDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Rejilla de días.
        weekRows.forEach { rowCells ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepSmall),
            ) {
                rowCells.forEach { date ->
                    if (date == null) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                        )
                    } else {
                        val kind = kindByDate[date]?.kind ?: DayKind.NONE
                        val isToday = date == today
                        val kindSuffix = when (kind) {
                            DayKind.PERFECT -> ", perfecto"
                            DayKind.IMPERFECT -> ", con fallos"
                            DayKind.NONE -> ", sin misiones"
                            DayKind.FUTURE -> ", futuro"
                        }
                        val cellDescription =
                            (if (isToday) "Hoy, " else "") +
                                "día ${date.dayOfMonth}" + kindSuffix
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .background(
                                    color = calendarDayColor(kind),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .then(
                                    if (isToday) {
                                        Modifier.border(
                                            width = 2.5.dp,
                                            color = PixelColors.Ink,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .semantics(mergeDescendants = true) {
                                    contentDescription = cellDescription
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = calendarDayTextColor(kind),
                            )
                        }
                    }
                }
                if (rowCells.size < 7) {
                    repeat(7 - rowCells.size) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                        )
                    }
                }
            }
        }

        // Leyenda breve.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LegendItem(color = calendarDayColor(DayKind.PERFECT), label = "Perfecto")
            LegendItem(color = calendarDayColor(DayKind.IMPERFECT), label = "Con fallos")
        }

        Text(
            text = "Los días de acampada pueden salir como con fallos.",
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = PixelColors.InkSoft,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Color de fondo de una celda según su valoración del día. */
private fun calendarDayColor(kind: DayKind): Color = when (kind) {
    DayKind.PERFECT -> Color(0xFFCDEBC0)
    DayKind.IMPERFECT -> Color(0xFFFBD9D9)
    DayKind.NONE -> PixelColors.CardWhite
    DayKind.FUTURE -> Color(0xFFE7E2D8)
}

/** Color del número de una celda según su valoración del día. */
private fun calendarDayTextColor(kind: DayKind): Color = when (kind) {
    DayKind.PERFECT -> PixelColors.GreenDark
    DayKind.IMPERFECT -> PixelColors.ErrorRed
    DayKind.NONE -> PixelColors.InkSoft
    DayKind.FUTURE -> PixelColors.DisabledInk
}

/** Un motivo de la leyenda: muestra de color y su etiqueta. */
@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(color, RoundedCornerShape(4.dp))
                .border(1.dp, PixelColors.WoodDark.copy(alpha = 0.35f), RoundedCornerShape(4.dp)),
        )
        Text(
            text = label,
            fontSize = 14.sp,
            color = PixelColors.WoodDark,
        )
    }
}
