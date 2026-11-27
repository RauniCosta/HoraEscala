package br.com.pontosync.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.FixedScaleWeekdayResolver
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.ScaleShiftPeriod
import br.com.pontosync.ui.share.CoordinatorIntentHelper
import br.com.pontosync.ui.theme.AmberDebitContainerLight
import br.com.pontosync.ui.theme.AmberDebitLight
import br.com.pontosync.ui.theme.EmeraldCreditContainerLight
import br.com.pontosync.ui.theme.EmeraldCreditLight
import br.com.pontosync.ui.theme.PurpleHolidayContainerLight
import br.com.pontosync.ui.theme.PurpleHolidayLight
import br.com.pontosync.ui.theme.SlateCompensatedContainerLight
import br.com.pontosync.ui.theme.SlateCompensatedLight
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MONTH_HEADER_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("pt", "BR"))
private val BR_DAY_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
fun ScheduleCompensationScreen(
    uiState: ScheduleUiState,
    onChangeMonth: (Long) -> Unit,
    onToggleDate: (String) -> Unit,
    onSelectShiftPeriod: (ScaleShiftPeriod) -> Unit,
    onSubmitSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // RESUMO COMPACTO DE SALDO NO TOPO
        uiState.balanceReport?.let { balance ->
            val isPositive = balance.availableMinutesToSchedule >= 0
            Surface(
                color = if (isPositive) EmeraldCreditContainerLight else AmberDebitContainerLight,
                contentColor = if (isPositive) EmeraldCreditLight else AmberDebitLight,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Saldo Disponível",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = uiState.activeScaleLabel,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = balance.formattedAvailableBalance,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        // 1. CALENDÁRIO MENSAL INTERATIVO (SELECIONE OS DIAS)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "1. Selecione os Dias no Calendário",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                InteractiveCalendarMonth(
                    yearMonthStr = uiState.displayedYearMonth,
                    activeScaleCode = uiState.activeScaleCode,
                    selectedDates = uiState.selectedDates,
                    scheduledDates = uiState.scheduledCompensations.map { it.targetDate }.toSet(),
                    holidays = uiState.holidays,
                    onPreviousMonth = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChangeMonth(-1)
                    },
                    onNextMonth = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChangeMonth(1)
                    },
                    onToggleDate = { isoDate ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleDate(isoDate)
                    }
                )
            }
        }

        // 2. ESCALA FIXA POR DIA SELECIONADO
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "2. Carga da Escala Fixa (${uiState.activeScaleLabel})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                val weeklySummary = remember(uiState.activeScaleCode) {
                    FixedScaleWeekdayResolver.weeklyWorkDaysSummary(uiState.activeScaleCode)
                }

                // Tira de referência rápida da escala semanal fixa
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weeklySummary.forEach { dayShift ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dayShift.shortDayPt,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (dayShift.isWorkDay) dayShift.formattedWorkload else "COM",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (dayShift.isWorkDay) EmeraldCreditLight else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                val dayShifts = if (uiState.selectedDayShifts.isNotEmpty()) {
                    uiState.selectedDayShifts
                } else {
                    uiState.selectedDates.sorted().map { date ->
                        date to FixedScaleWeekdayResolver.resolveForDate(date, uiState.activeScaleCode)
                    }
                }

                if (dayShifts.isEmpty()) {
                    Text(
                        text = "Toque nos dias desejados no calendário acima. A carga horária é calculada automaticamente conforme a escala fixa de cada dia da semana.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    dayShifts.forEach { (isoDate, shift) ->
                        val brDate = runCatching { LocalDate.parse(isoDate).format(BR_DAY_FMT) }.getOrDefault(isoDate)
                        Surface(
                            color = EmeraldCreditContainerLight,
                            contentColor = EmeraldCreditLight,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$brDate • ${shift.dayNamePt}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = shift.shiftPeriod?.scheduleRange ?: (shift.offReason ?: "Sem expediente"),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text(
                                    text = "-${shift.formattedWorkload}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // FEEDBACK SE HOUVER
        uiState.feedbackMessage?.let { msg ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (uiState.isError) AmberDebitContainerLight else EmeraldCreditContainerLight
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isError) Icons.Default.WarningAmber else Icons.Default.CheckCircleOutline,
                        contentDescription = null,
                        tint = if (uiState.isError) AmberDebitLight else EmeraldCreditLight
                    )
                    Text(
                        text = msg,
                        color = if (uiState.isError) AmberDebitLight else EmeraldCreditLight,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 3. MONTAGEM DO E-MAIL SIMPLES (CARGA COMPENSADA + DIAS SELECIONADOS)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "3. Resumo & E-mail para a Coordenação",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                val formattedDays = uiState.selectedDates.sorted().map { iso ->
                    runCatching { LocalDate.parse(iso).format(BR_DAY_FMT) }.getOrDefault(iso)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Dias selecionados (${formattedDays.size}):",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (formattedDays.isEmpty()) "Nenhum" else formattedDays.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Carga horária compensada:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = DurationFormatter.formatUnsignedMinutes(uiState.totalSelectedMinutes),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EmeraldCreditLight
                    )
                }

                HorizontalDivider()

                uiState.sharePayload?.let { payload ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = payload.body,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSubmitSchedule()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.EventAvailable, contentDescription = null)
                        Text(
                            text = " Salvar Dias na Agenda",
                            modifier = Modifier.padding(start = 6.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSubmitSchedule()
                            CoordinatorIntentHelper.launchCoordinatorShare(context, payload)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Text(
                            text = " Confirmar e Enviar E-mail",
                            modifier = Modifier.padding(start = 6.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveCalendarMonth(
    yearMonthStr: String,
    activeScaleCode: String,
    selectedDates: Set<String>,
    scheduledDates: Set<String>,
    holidays: List<Holiday>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleDate: (String) -> Unit
) {
    val yearMonth = remember(yearMonthStr) {
        runCatching { YearMonth.parse(yearMonthStr) }.getOrDefault(YearMonth.of(2026, 11))
    }
    val holidayMap = remember(holidays) { holidays.associateBy { it.date } }
    val firstOfMonth = yearMonth.atDay(1)
    // Sunday = 0, Monday = 1 ... Saturday = 6
    val leadingEmptyCells = firstOfMonth.dayOfWeek.value % 7
    val daysInMonth = yearMonth.lengthOfMonth()
    val totalCells = ((leadingEmptyCells + daysInMonth + 6) / 7) * 7

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Cabeçalho < Mês Ano >
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPreviousMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mês anterior")
            }
            Text(
                text = yearMonth.atDay(1).format(MONTH_HEADER_FMT).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onNextMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo mês")
            }
        }

        // Dias da semana
        val weekLabels = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")
        Row(modifier = Modifier.fillMaxWidth()) {
            weekLabels.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Grade de dias (semanas)
        val rows = totalCells / 7
        for (row in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (col in 0 until 7) {
                    val cellIndex = row * 7 + col
                    val dayNumber = cellIndex - leadingEmptyCells + 1
                    if (dayNumber !in 1..daysInMonth) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                    } else {
                        val date = yearMonth.atDay(dayNumber)
                        val isoDate = date.toString()
                        val dayShift = FixedScaleWeekdayResolver.resolveForDate(isoDate, activeScaleCode)
                        val isHoliday = holidayMap.containsKey(isoDate)
                        val isOffScale = !dayShift.isWorkDay
                        val isSelected = selectedDates.contains(isoDate)
                        val isAlreadyScheduled = scheduledDates.contains(isoDate)
                        val isSelectable = !isHoliday && !isOffScale

                        val bgColor = when {
                            isSelected -> EmeraldCreditLight
                            isAlreadyScheduled -> SlateCompensatedContainerLight
                            isHoliday -> PurpleHolidayContainerLight
                            isOffScale -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            else -> Color.Transparent
                        }
                        val textColor = when {
                            isSelected -> Color.White
                            isAlreadyScheduled -> SlateCompensatedLight
                            isHoliday -> PurpleHolidayLight
                            isOffScale -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.onSurface
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgColor)
                                .then(
                                    if (isSelectable && !isSelected) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(enabled = isSelectable) {
                                    onToggleDate(isoDate)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = dayNumber.toString(),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (isSelected || isAlreadyScheduled || isHoliday) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = textColor
                                )
                                if (isSelectable) {
                                    Text(
                                        text = dayShift.formattedWorkload,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = if (isSelected) Color.White.copy(alpha = 0.9f) else EmeraldCreditLight
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Legenda enxuta
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CalendarLegendItem(color = EmeraldCreditLight, label = "Selecionado")
            CalendarLegendItem(color = SlateCompensatedLight, label = "Já Agendado")
            CalendarLegendItem(color = PurpleHolidayLight, label = "Feriado/DSR/COM")
        }
    }
}

@Composable
private fun CalendarLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
