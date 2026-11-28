package br.com.pontosync.ui.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.pontosync.domain.model.DailyScaleShift
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.FixedScaleWeekdayResolver
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.model.ScaleShiftPeriod
import br.com.pontosync.domain.usecase.CoordinatorSharePayload
import br.com.pontosync.ui.components.EditorialHairline
import br.com.pontosync.ui.components.EditorialSectionHeader
import br.com.pontosync.ui.components.EditorialSheet
import br.com.pontosync.ui.components.EditorialStatusBanner
import br.com.pontosync.ui.components.HumanDateFormatter
import br.com.pontosync.ui.components.ImpeccableMotion
import br.com.pontosync.ui.components.PrimaryInkButton
import br.com.pontosync.ui.share.CoordinatorIntentHelper
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import br.com.pontosync.ui.theme.TabularNumberStyle
import java.time.YearMonth

@Suppress("UNUSED_PARAMETER")
@Composable
fun ScheduleCompensationScreen(
    uiState: ScheduleUiState,
    onChangeMonth: (Long) -> Unit,
    onToggleDate: (String) -> Unit,
    onSelectShiftPeriod: (ScaleShiftPeriod) -> Unit,
    onUpdateEmployeeName: (String) -> Unit,
    onUpdateEmployeeRole: (String) -> Unit,
    onUpdateCoordinatorEmail: (String) -> Unit,
    onUpdateRecipientGreeting: (String) -> Unit,
    onUpdateAdditionalNote: (String) -> Unit,
    onSubmitSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val dayShifts = if (uiState.selectedDayShifts.isNotEmpty()) {
        uiState.selectedDayShifts
    } else {
        uiState.selectedDates.sorted().map { date ->
            date to FixedScaleWeekdayResolver.resolveForDate(date, uiState.activeScaleCode)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        uiState.balanceReport?.let { balance ->
            ScheduleHeaderStrip(balance = balance, scaleLabel = uiState.activeScaleLabel)
        }

        EditorialSheet {
            EditorialCalendarMonth(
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

        WeeklyScaleStrip(activeScaleCode = uiState.activeScaleCode)

        uiState.feedbackMessage?.let { msg ->
            EditorialStatusBanner(
                message = msg,
                isError = uiState.isError,
                icon = if (uiState.isError) Icons.Outlined.WarningAmber else Icons.Outlined.CheckCircle
            )
        }

        SelectedDaysSummarySection(
            dayShifts = dayShifts,
            totalSelectedMinutes = uiState.totalSelectedMinutes,
            availableBalanceMinutes = uiState.balanceReport?.availableMinutesToSchedule
        )

        uiState.sharePayload?.let { payload ->
            CoordinatorDispatchSection(
                uiState = uiState,
                payload = payload,
                hasSelectedDays = uiState.selectedDates.isNotEmpty(),
                onUpdateEmployeeName = onUpdateEmployeeName,
                onUpdateEmployeeRole = onUpdateEmployeeRole,
                onUpdateCoordinatorEmail = onUpdateCoordinatorEmail,
                onUpdateRecipientGreeting = onUpdateRecipientGreeting,
                onUpdateAdditionalNote = onUpdateAdditionalNote,
                onSaveAndSend = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSubmitSchedule()
                    CoordinatorIntentHelper.launchCoordinatorShare(context, payload)
                },
                onSaveOnly = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSubmitSchedule()
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ScheduleHeaderStrip(
    balance: OverallBalanceReport,
    scaleLabel: String
) {
    val palette = PontoSyncThemeDefaults.palette
    val isPositive = balance.availableMinutesToSchedule >= 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Agendar compensação",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.inkPrimary
            )
            Text(
                text = scaleLabel,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "Saldo livre",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
            Text(
                text = balance.formattedAvailableBalance,
                style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                color = if (isPositive) palette.credit else palette.debit
            )
        }
    }
}

@Composable
private fun WeeklyScaleStrip(activeScaleCode: String) {
    val palette = PontoSyncThemeDefaults.palette
    val weeklySummary = remember(activeScaleCode) {
        FixedScaleWeekdayResolver.weeklyWorkDaysSummary(activeScaleCode)
    }

    EditorialSheet {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            weeklySummary.forEachIndexed { index, dayShift ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = dayShift.shortDayPt,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    Text(
                        text = if (dayShift.isWorkDay) dayShift.formattedWorkload else "COM",
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                        fontWeight = FontWeight.SemiBold,
                        color = if (dayShift.isWorkDay) palette.inkPrimary else palette.inkMuted
                    )
                }
                if (index < weeklySummary.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight(0.65f)
                            .background(palette.hairline)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedDaysSummarySection(
    dayShifts: List<Pair<String, DailyScaleShift>>,
    totalSelectedMinutes: Int,
    availableBalanceMinutes: Int?
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Dias selecionados",
            trailing = {
                if (dayShifts.isNotEmpty()) {
                    Text(
                        text = DurationFormatter.formatUnsignedMinutes(totalSelectedMinutes),
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        color = palette.inkPrimary
                    )
                }
            }
        )

        EditorialSheet {
            if (dayShifts.isEmpty()) {
                Text(
                    text = "Toque nos dias úteis no calendário acima. A carga horária segue automaticamente a escala de cada dia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                dayShifts.forEachIndexed { index, (isoDate, shift) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${HumanDateFormatter.formatShortDate(isoDate)} · ${shift.dayNamePt}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = shift.shiftPeriod?.scheduleRange ?: (shift.offReason ?: "Sem expediente"),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        Text(
                            text = "-${shift.formattedWorkload}",
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            color = palette.inkPrimary
                        )
                    }
                    if (index < dayShifts.lastIndex) {
                        EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }

                if (availableBalanceMinutes != null) {
                    val remaining = availableBalanceMinutes - totalSelectedMinutes
                    EditorialHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceSubtle.copy(alpha = 0.5f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Saldo estimado após compensar",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = DurationFormatter.formatSignedMinutes(remaining),
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            color = if (remaining >= 0) palette.credit else palette.debit
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoordinatorDispatchSection(
    uiState: ScheduleUiState,
    payload: CoordinatorSharePayload,
    hasSelectedDays: Boolean,
    onUpdateEmployeeName: (String) -> Unit,
    onUpdateEmployeeRole: (String) -> Unit,
    onUpdateCoordinatorEmail: (String) -> Unit,
    onUpdateRecipientGreeting: (String) -> Unit,
    onUpdateAdditionalNote: (String) -> Unit,
    onSaveAndSend: () -> Unit,
    onSaveOnly: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    var showComposer by rememberSaveable { mutableStateOf(false) }

    val subtitle = when {
        showComposer -> "Ocultar campos e prévia do e-mail"
        uiState.coordinatorEmail.isNotBlank() -> "Para: ${uiState.coordinatorEmail}"
        uiState.employeeName.isNotBlank() -> "Remetente: ${uiState.employeeName} · tocar para editar"
        else -> "Personalizar remetente, destinatário e prévia"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorialSheet {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showComposer = !showComposer }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "E-mail para a coordenação",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                Icon(
                    imageVector = if (showComposer) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.inkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = showComposer,
                enter = expandVertically(tween(ImpeccableMotion.STANDARD_MS, easing = ImpeccableMotion.StandardEasing)) +
                    fadeIn(tween(ImpeccableMotion.FAST_MS)),
                exit = shrinkVertically(tween(ImpeccableMotion.FAST_MS, easing = ImpeccableMotion.StandardEasing)) +
                    fadeOut(tween(ImpeccableMotion.FAST_MS))
            ) {
                EmailComposerFieldsAndPreview(
                    uiState = uiState,
                    payload = payload,
                    onUpdateEmployeeName = onUpdateEmployeeName,
                    onUpdateEmployeeRole = onUpdateEmployeeRole,
                    onUpdateCoordinatorEmail = onUpdateCoordinatorEmail,
                    onUpdateRecipientGreeting = onUpdateRecipientGreeting,
                    onUpdateAdditionalNote = onUpdateAdditionalNote
                )
            }
        }

        // Uma única ação primária na tela + ação secundária discreta
        PrimaryInkButton(
            text = "Confirmar e enviar e-mail",
            icon = Icons.AutoMirrored.Outlined.Send,
            onClick = onSaveAndSend,
            enabled = hasSelectedDays
        )

        TextButton(
            onClick = onSaveOnly,
            enabled = hasSelectedDays,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                text = "Apenas salvar na agenda",
                style = MaterialTheme.typography.labelLarge,
                color = if (hasSelectedDays) palette.inkSecondary else palette.inkMuted
            )
        }
    }
}

@Composable
private fun EmailComposerFieldsAndPreview(
    uiState: ScheduleUiState,
    payload: CoordinatorSharePayload,
    onUpdateEmployeeName: (String) -> Unit,
    onUpdateEmployeeRole: (String) -> Unit,
    onUpdateCoordinatorEmail: (String) -> Unit,
    onUpdateRecipientGreeting: (String) -> Unit,
    onUpdateAdditionalNote: (String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.surface,
        unfocusedContainerColor = palette.surface,
        focusedBorderColor = palette.actionPrimary,
        unfocusedBorderColor = palette.hairline
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceSubtle.copy(alpha = 0.4f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = uiState.employeeName,
            onValueChange = onUpdateEmployeeName,
            label = { Text("Seu nome") },
            placeholder = { Text("Nome completo para assinatura") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = uiState.employeeRole,
            onValueChange = onUpdateEmployeeRole,
            label = { Text("Cargo ou setor (opcional)") },
            placeholder = { Text("Ex.: Analista, Professor, Monitor...") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = uiState.coordinatorEmail,
            onValueChange = onUpdateCoordinatorEmail,
            label = { Text("E-mail do destinatário (opcional)") },
            placeholder = { Text("coordenacao@empresa.com") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = uiState.recipientGreeting,
            onValueChange = onUpdateRecipientGreeting,
            label = { Text("Saudação / destinatário") },
            placeholder = { Text("Coordenação, RH ou nome do gestor") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = uiState.additionalNote,
            onValueChange = onUpdateAdditionalNote,
            label = { Text("Observação adicional (opcional)") },
            placeholder = { Text("Mensagem complementar no e-mail") },
            maxLines = 2,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        EditorialHairline(modifier = Modifier.padding(vertical = 4.dp))

        Text(
            text = "Assunto: ${payload.subject}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .background(palette.hairline, RoundedCornerShape(2.dp))
            )
            Text(
                text = payload.body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
    }
}

@Composable
private fun EditorialCalendarMonth(
    yearMonthStr: String,
    activeScaleCode: String,
    selectedDates: Set<String>,
    scheduledDates: Set<String>,
    holidays: List<Holiday>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleDate: (String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val yearMonth = remember(yearMonthStr) {
        runCatching { YearMonth.parse(yearMonthStr) }.getOrDefault(YearMonth.of(2026, 11))
    }
    val holidayMap = remember(holidays) { holidays.associateBy { it.date } }
    val firstOfMonth = yearMonth.atDay(1)
    val leadingEmptyCells = firstOfMonth.dayOfWeek.value % 7
    val daysInMonth = yearMonth.lengthOfMonth()
    val totalCells = ((leadingEmptyCells + daysInMonth + 6) / 7) * 7

    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = HumanDateFormatter.formatYearMonth(yearMonth.toString()),
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Mês anterior",
                        tint = palette.inkPrimary
                    )
                }
                IconButton(onClick = onNextMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Próximo mês",
                        tint = palette.inkPrimary
                    )
                }
            }
        }

        val weekLabels = listOf("D", "S", "T", "Q", "Q", "S", "S")
        Row(modifier = Modifier.fillMaxWidth()) {
            weekLabels.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }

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
                        val isoDate = yearMonth.atDay(dayNumber).toString()
                        val dayShift = FixedScaleWeekdayResolver.resolveForDate(isoDate, activeScaleCode)
                        CalendarDayCell(
                            dayNumber = dayNumber,
                            workloadText = dayShift.formattedWorkload.removePrefix("0"),
                            isWorkDay = dayShift.isWorkDay,
                            isHoliday = holidayMap.containsKey(isoDate),
                            isSelected = selectedDates.contains(isoDate),
                            isScheduled = scheduledDates.contains(isoDate),
                            onClick = { onToggleDate(isoDate) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        EditorialHairline(modifier = Modifier.padding(top = 4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CalendarLegendDot(color = palette.actionPrimary, label = "Selecionado")
            CalendarLegendDot(color = palette.scheduled, label = "Agendado")
            CalendarLegendDot(color = palette.holiday, label = "Feriado")
        }
    }
}

private data class CalendarCellVisual(
    val background: Color,
    val numberColor: Color,
    val subColor: Color,
    val numberWeight: FontWeight,
    val showBorder: Boolean
)

private fun resolveCalendarCellVisual(
    palette: br.com.pontosync.ui.theme.PontoSyncPalette,
    isWorkDay: Boolean,
    isHoliday: Boolean,
    isSelected: Boolean,
    isScheduled: Boolean
): CalendarCellVisual {
    return when {
        isSelected -> CalendarCellVisual(
            background = palette.actionPrimary,
            numberColor = palette.onActionPrimary,
            subColor = palette.onActionPrimary.copy(alpha = 0.78f),
            numberWeight = FontWeight.SemiBold,
            showBorder = false
        )
        isScheduled -> CalendarCellVisual(
            background = palette.scheduledWash,
            numberColor = palette.scheduled,
            subColor = palette.scheduled.copy(alpha = 0.85f),
            numberWeight = FontWeight.SemiBold,
            showBorder = false
        )
        isHoliday -> CalendarCellVisual(
            background = palette.holidayWash,
            numberColor = palette.holiday,
            subColor = palette.holiday,
            numberWeight = FontWeight.SemiBold,
            showBorder = false
        )
        !isWorkDay -> CalendarCellVisual(
            background = Color.Transparent,
            numberColor = palette.inkMuted.copy(alpha = 0.55f),
            subColor = palette.inkMuted,
            numberWeight = FontWeight.Medium,
            showBorder = false
        )
        else -> CalendarCellVisual(
            background = Color.Transparent,
            numberColor = palette.inkPrimary,
            subColor = palette.inkMuted,
            numberWeight = FontWeight.Medium,
            showBorder = true
        )
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    workloadText: String,
    isWorkDay: Boolean,
    isHoliday: Boolean,
    isSelected: Boolean,
    isScheduled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PontoSyncThemeDefaults.palette
    val isSelectable = isWorkDay && !isHoliday
    val visual = resolveCalendarCellVisual(palette, isWorkDay, isHoliday, isSelected, isScheduled)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(visual.background)
            .then(
                if (visual.showBorder) {
                    Modifier.border(0.8.dp, palette.hairline, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .clickable(enabled = isSelectable, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                fontWeight = visual.numberWeight,
                color = visual.numberColor
            )
            if (isSelectable) {
                Text(
                    text = workloadText,
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle).copy(
                        fontSize = 9.sp,
                        lineHeight = 11.sp
                    ),
                    color = visual.subColor
                )
            } else if (isHoliday) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(4.dp)
                        .background(palette.holiday, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String) {
    val palette = PontoSyncThemeDefaults.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary
        )
    }
}
