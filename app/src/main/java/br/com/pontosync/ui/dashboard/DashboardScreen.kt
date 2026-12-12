package br.com.pontosync.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.MonthForecastSummary
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.VerbaCode
import br.com.pontosync.ui.components.EditorialHairline
import br.com.pontosync.ui.components.EditorialProportionStrip
import br.com.pontosync.ui.components.EditorialSectionHeader
import br.com.pontosync.ui.components.EditorialSheet
import br.com.pontosync.ui.components.HumanDateFormatter
import br.com.pontosync.ui.components.ImpeccableMotion
import br.com.pontosync.ui.components.PrimaryInkButton
import br.com.pontosync.ui.components.PunchLogList
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import br.com.pontosync.ui.theme.TabularNumberStyle

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onToggleMonth: (String) -> Unit,
    onDeleteMonth: (String) -> Unit,
    onDeleteCompensation: (Long) -> Unit,
    onNavigateToSchedule: () -> Unit,
    onNavigateToImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val latestSheet = uiState.sheets.firstOrNull()
    val scaleTag = latestSheet?.let { sheet ->
        val code = sheet.schedules.firstOrNull()?.scaleCode ?: "P1383"
        "$code · ${sheet.employee.weeklyContractHours}h"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            BalanceEditorialHero(
                uiState = uiState,
                scaleTag = scaleTag ?: uiState.activeScaleCode,
                hasSheets = uiState.sheets.isNotEmpty() || uiState.openForecastMonths.isNotEmpty(),
                onPrimaryAction = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (uiState.sheets.isEmpty() && uiState.openForecastMonths.isEmpty()) {
                        onNavigateToImport()
                    } else {
                        onNavigateToSchedule()
                    }
                }
            )
        }

        if (uiState.openForecastMonths.isNotEmpty()) {
            item {
                OpenForecastMonthsSection(
                    forecasts = uiState.openForecastMonths,
                    onImportToHomologate = onNavigateToImport
                )
            }
        }

        item {
            ScheduledCompensationsSection(
                compensations = uiState.scheduledCompensations,
                onDeleteCompensation = { id ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDeleteCompensation(id)
                }
            )
        }

        item {
            CompetenciesLedgerSection(
                sheets = uiState.sheets,
                expandedYearMonth = uiState.expandedYearMonth,
                onToggleMonth = { ym ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMonth(ym)
                },
                onDeleteMonth = { ym ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDeleteMonth(ym)
                },
                onNavigateToImport = onNavigateToImport
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun BalanceEditorialHero(
    uiState: DashboardUiState,
    scaleTag: String?,
    hasSheets: Boolean,
    onPrimaryAction: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val report = uiState.balanceReport
    val hasForecast = uiState.openForecastMonths.isNotEmpty()
    val effectiveBalance = if (hasForecast) uiState.projectedAvailableMinutes else report.availableMinutesToSchedule
    val isPositive = effectiveBalance >= 0
    val statusAccent = if (isPositive) palette.credit else palette.debit

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(statusAccent, CircleShape)
                    )
                    Text(
                        text = when {
                            hasForecast -> "Saldo projetado"
                            isPositive -> "Saldo homologado"
                            else -> "Saldo a repor"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (scaleTag != null) {
                    Text(
                        text = scaleTag,
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = palette.inkMuted
                    )
                }
            }

            Text(
                text = if (hasForecast) uiState.formattedProjectedBalance else report.formattedAvailableBalance,
                style = MaterialTheme.typography.displayLarge,
                color = if (isPositive) palette.inkPrimary else palette.debit
            )
        }

        if (report.totalCreditMinutesV154 > 0) {
            EditorialProportionStrip(report = report)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Homologado",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )
                Text(
                    text = report.formattedNetSheetBalance,
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    color = palette.inkPrimary
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(palette.hairline)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "Previsão",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )
                Text(
                    text = if (hasForecast) uiState.formattedOpenForecastNet else "00:00",
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    color = when {
                        !hasForecast -> palette.inkMuted
                        uiState.openForecastNetMinutes >= 0 -> palette.credit
                        else -> palette.debit
                    }
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(palette.hairline)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Text(
                    text = "Agendado",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )
                Text(
                    text = if (report.plannedCompensationMinutes > 0) {
                        "-${DurationFormatter.formatUnsignedMinutes(report.plannedCompensationMinutes)}"
                    } else {
                        "00:00"
                    },
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    color = if (report.plannedCompensationMinutes > 0) palette.scheduled else palette.inkPrimary
                )
            }
        }

        PrimaryInkButton(
            text = if (hasSheets) "Emitir carta de compensação / débito" else "Importar espelho na Central",
            icon = if (hasSheets) Icons.Outlined.CalendarToday else Icons.Outlined.Description,
            onClick = onPrimaryAction
        )
    }
}

@Composable
private fun OpenForecastMonthsSection(
    forecasts: List<MonthForecastSummary>,
    onImportToHomologate: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Previsão em aberto (aguardando espelho)",
            trailing = {
                TextButton(
                    onClick = onImportToHomologate,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text("Homologar →", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                }
            }
        )
        EditorialSheet(containerColor = palette.surfaceSubtle.copy(alpha = 0.55f)) {
            forecasts.forEachIndexed { idx, f ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = HumanDateFormatter.formatYearMonth(f.referenceYearMonth),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "${f.receiptsCount} comprovante(s) em ${f.daysTracked} dia(s) · não homologado",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                    Text(
                        text = f.formattedEstimatedNet,
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        fontWeight = FontWeight.SemiBold,
                        color = if (f.estimatedNetMinutes >= 0) palette.credit else palette.debit
                    )
                }
                if (idx < forecasts.lastIndex) {
                    EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun ScheduledCompensationsSection(
    compensations: List<CompensationRequest>,
    onDeleteCompensation: (Long) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Compensações agendadas",
            trailing = {
                if (compensations.isNotEmpty()) {
                    val countLabel = if (compensations.size == 1) "1 dia" else "${compensations.size} dias"
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.scheduled
                    )
                }
            }
        )

        EditorialSheet {
            if (compensations.isEmpty()) {
                Text(
                    text = "Nenhuma folga agendada. Escolha os dias na aba Agenda para abater do saldo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                compensations.forEachIndexed { index, req ->
                    ScheduledCompensationRow(
                        request = req,
                        onDelete = { onDeleteCompensation(req.id) }
                    )
                    if (index < compensations.lastIndex) {
                        EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduledCompensationRow(
    request: CompensationRequest,
    onDelete: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .background(palette.scheduledWash, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = HumanDateFormatter.formatShortDate(request.targetDate),
                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                color = palette.scheduled,
                fontWeight = FontWeight.SemiBold
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = HumanDateFormatter.formatShortWeekday(request.targetDate),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.inkPrimary
            )
            Text(
                text = request.justification,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "-${DurationFormatter.formatUnsignedMinutes(request.requestedMinutes)}",
            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
            color = palette.scheduled
        )
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Remover agendamento",
                tint = palette.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CompetenciesLedgerSection(
    sheets: List<TimeCardSheet>,
    expandedYearMonth: String?,
    onToggleMonth: (String) -> Unit,
    onDeleteMonth: (String) -> Unit,
    onNavigateToImport: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Competências",
            trailing = {
                if (sheets.isNotEmpty()) {
                    Text(
                        text = "${sheets.size} ${if (sheets.size == 1) "mês" else "meses"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkMuted
                    )
                }
            }
        )

        EditorialSheet {
            if (sheets.isEmpty()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Nenhum espelho importado ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                    TextButton(
                        onClick = onNavigateToImport,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            text = "Ir para Importar",
                            color = palette.credit,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                sheets.forEachIndexed { index, sheet ->
                    CompetencyLedgerRow(
                        sheet = sheet,
                        isExpanded = expandedYearMonth == sheet.referenceYearMonth,
                        onToggle = { onToggleMonth(sheet.referenceYearMonth) },
                        onDelete = { onDeleteMonth(sheet.referenceYearMonth) }
                    )
                    if (index < sheets.lastIndex) {
                        EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompetencyLedgerRow(
    sheet: TimeCardSheet,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val v003 = sheet.minutesForVerba(VerbaCode.V003)
    val v154 = sheet.minutesForVerba(VerbaCode.V154)
    val d036 = sheet.minutesForVerba(VerbaCode.D036)
    val c502 = sheet.minutesForVerba(VerbaCode.C502)
    val net = v154 - d036 - c502
    val scaleCode = sheet.schedules.firstOrNull()?.scaleCode ?: "P1383"

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = HumanDateFormatter.formatYearMonth(sheet.referenceYearMonth),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = "Escala $scaleCode · Extras +${DurationFormatter.formatUnsignedMinutes(v154)}",
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                    color = palette.inkSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = DurationFormatter.formatSignedMinutes(net),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    color = if (net >= 0) palette.credit else palette.debit
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Recolher detalhes" else "Expandir detalhes",
                    tint = palette.inkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(tween(ImpeccableMotion.STANDARD_MS, easing = ImpeccableMotion.StandardEasing)) +
                fadeIn(tween(ImpeccableMotion.FAST_MS)),
            exit = shrinkVertically(tween(ImpeccableMotion.FAST_MS, easing = ImpeccableMotion.StandardEasing)) +
                fadeOut(tween(ImpeccableMotion.FAST_MS))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle.copy(alpha = 0.45f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    InlineVerbaCell("V003", DurationFormatter.formatUnsignedMinutes(v003))
                    InlineVerbaCell("V154", "+${DurationFormatter.formatUnsignedMinutes(v154)}")
                    InlineVerbaCell("D036", "-${DurationFormatter.formatUnsignedMinutes(d036)}")
                    InlineVerbaCell("C502", "-${DurationFormatter.formatUnsignedMinutes(c502)}")
                }
                EditorialHairline()
                PunchLogList(punches = sheet.dailyPunches)
                EditorialHairline()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${sheet.dailyPunches.size} dias registrados",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted
                    )
                    TextButton(
                        onClick = onDelete,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Remover mês",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.debit
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineVerbaCell(code: String, value: String) {
    val palette = PontoSyncThemeDefaults.palette
    Column {
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary
        )
    }
}
