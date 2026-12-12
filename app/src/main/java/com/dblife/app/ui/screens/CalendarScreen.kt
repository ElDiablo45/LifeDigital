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
import com.dblife.app.ui.components.PixelBackground
import com.dblife.app.ui.components.PixelCheckIcon
import com.dblife.app.ui.components.PixelCrossIcon
import com.dblife.app.ui.components.PixelScene
import com.dblife.app.ui.components.pixelGlassColor
import com.dblife.app.ui.components.pixelSubtleBorder
import com.dblife.app.ui.components.pixelBorderColor
import com.dblife.app.ui.components.pixelGreenActionColor
import com.dblife.app.ui.components.pixelScreenColor
import com.dblife.app.ui.components.pixelSurfaceVariantColor
import com.dblife.app.ui.components.pixelCardColor
import com.dblife.app.ui.components.pixelPrimaryText
import com.dblife.app.ui.components.pixelSecondaryText
import com.dblife.app.ui.components.pixelGreenText
import com.dblife.app.ui.components.pixelErrorText
import com.dblife.app.ui.components.pixelCardElevation
import com.dblife.app.ui.components.PixelPrimaryButton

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

    // Escena PLAZA atenuada con velo medio («Aldea viva»): la cabecera y el
    // aviso van sobre el velo; mes, rejilla y leyenda en un panel de cristal.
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
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                color = pixelPrimaryText(),
                modifier = Modifier.weight(1f),
            )
            PixelPrimaryButton(
                text = "Volver",
                onClick = onBack,
                modifier = Modifier.height(PixelSpacing.ButtonHeight),
            )
        }

        if (errorMessage != null) {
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

        // Panel único de cristal: navegación de mes, rejilla y leyenda.
        Surface(
            color = pixelGlassColor(),
            border = pixelSubtleBorder(),
            shape = RoundedCornerShape(20.dp),
            shadowElevation = pixelCardElevation(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(PixelSpacing.StepLarge),
                verticalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
            ) {
        // Mes anterior / título / mes siguiente.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PixelSpacing.StepMedium),
            modifier = Modifier.fillMaxWidth(),
        ) {
            PixelPrimaryButton(
                text = "‹",
                onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                modifier = Modifier
                    .size(width = 52.dp, height = PixelSpacing.ButtonHeight)
                    .semantics { contentDescription = "Mes anterior" },
                fontSize = 22.sp,
            )
            Text(
                text = monthTitle,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = pixelPrimaryText(),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            PixelPrimaryButton(
                text = "›",
                onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                modifier = Modifier
                    .size(width = 52.dp, height = PixelSpacing.ButtonHeight)
                    .semantics { contentDescription = "Mes siguiente" },
                fontSize = 22.sp,
            )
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
                    color = pixelSecondaryText(),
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
                                            color = pixelPrimaryText(),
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
                            // El número lleva siempre la tinta primaria: con
                            // el color por tipo el contraste caía por debajo
                            // de 4.5:1 en claro sobre los tintes de la celda.
                            // El tipo se sigue distinguiendo por el tinte de
                            // fondo y por la marca ✓/✕ en su color.
                            Text(
                                text = date.dayOfMonth.toString(),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = pixelPrimaryText(),
                            )
                            // Marca no-color: perfecto ✓ e imperfecto ✕ en la
                            // esquina, además del tinte de la celda.
                            when (kind) {
                                DayKind.PERFECT -> PixelCheckIcon(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(11.dp),
                                    color = calendarDayTextColor(kind),
                                )
                                DayKind.IMPERFECT -> PixelCrossIcon(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(11.dp),
                                    color = calendarDayTextColor(kind),
                                )
                                else -> Unit
                            }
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
            LegendItem(kind = DayKind.PERFECT, label = "Perfecto")
            LegendItem(kind = DayKind.IMPERFECT, label = "Con fallos")
        }

        Text(
            text = "Los días de acampada pueden salir como con fallos.",
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = pixelSecondaryText(),
            modifier = Modifier.fillMaxWidth(),
        )
            }
        }
        }
    }
}

/**
 * Fondo de una celda según su valoración del día, con tokens del tema:
 * tinte verde/rojo de acción sobre el fondo de pantalla en ambos temas.
 */
@Composable
private fun calendarDayColor(kind: DayKind): Color = when (kind) {
    DayKind.PERFECT -> pixelGreenActionColor().copy(alpha = 0.28f)
    DayKind.IMPERFECT -> pixelErrorText().copy(alpha = 0.22f)
    DayKind.NONE -> pixelCardColor()
    DayKind.FUTURE -> pixelSurfaceVariantColor().copy(alpha = 0.7f)
}

/**
 * Color de la marca ✓/✕ de una celda según su valoración (el número lleva
 * siempre `pixelPrimaryText()`; como icono con significado basta ≥3:1).
 */
@Composable
private fun calendarDayTextColor(kind: DayKind): Color = when (kind) {
    DayKind.PERFECT -> pixelGreenText()
    DayKind.IMPERFECT -> pixelErrorText()
    DayKind.NONE -> pixelSecondaryText()
    DayKind.FUTURE -> pixelSecondaryText()
}

/** Un motivo de la leyenda: muestra con la misma marca no-color de la celda. */
@Composable
private fun LegendItem(kind: DayKind, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .background(calendarDayColor(kind), RoundedCornerShape(6.dp))
                .border(1.dp, pixelBorderColor(), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            when (kind) {
                DayKind.PERFECT -> PixelCheckIcon(
                    modifier = Modifier.size(11.dp),
                    color = calendarDayTextColor(kind),
                )
                DayKind.IMPERFECT -> PixelCrossIcon(
                    modifier = Modifier.size(11.dp),
                    color = calendarDayTextColor(kind),
                )
                else -> Unit
            }
        }
        Text(
            text = label,
            fontSize = 14.sp,
            color = pixelSecondaryText(),
        )
    }
}
