package br.com.pontosync.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.VerbaCode
import br.com.pontosync.ui.theme.AmberDebitContainerLight
import br.com.pontosync.ui.theme.AmberDebitLight
import br.com.pontosync.ui.theme.EmeraldCreditContainerLight
import br.com.pontosync.ui.theme.EmeraldCreditLight
import br.com.pontosync.ui.theme.SlateCompensatedContainerLight
import br.com.pontosync.ui.theme.SlateCompensatedLight
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val BR_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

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
    val report = uiState.balanceReport
    val haptic = LocalHapticFeedback.current
    val isPositive = report.availableMinutesToSchedule >= 0

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. SALDO TOTAL (+ OU -) LIMPO E OBJETIVO
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isPositive) EmeraldCreditContainerLight else AmberDebitContainerLight
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isPositive) "SALDO POSITIVO DISPONÍVEL" else "SALDO NEGATIVO A REPOR",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isPositive) EmeraldCreditLight else AmberDebitLight
                    )

                    Text(
                        text = report.formattedAvailableBalance,
                        style = MaterialTheme.typography.displayMedium,
                        color = if (isPositive) EmeraldCreditLight else AmberDebitLight
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = (if (isPositive) EmeraldCreditLight else AmberDebitLight).copy(alpha = 0.2f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Saldo nos Espelhos",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isPositive) EmeraldCreditLight else AmberDebitLight
                            )
                            Text(
                                text = report.formattedNetSheetBalance,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isPositive) EmeraldCreditLight else AmberDebitLight
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Total Agendado",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateCompensatedLight
                            )
                            Text(
                                text = "-${DurationFormatter.formatUnsignedMinutes(report.plannedCompensationMinutes)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SlateCompensatedLight
                            )
                        }
                    }
                }
            }
        }

        // 2. O QUE TEM AGENDADO
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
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
                            text = "Compensações Agendadas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = SlateCompensatedContainerLight,
                            contentColor = SlateCompensatedLight,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${uiState.scheduledCompensations.size} dia(s)",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (uiState.scheduledCompensations.isEmpty()) {
                        Text(
                            text = "Nenhuma compensação agendada no momento.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.scheduledCompensations.forEach { req ->
                            val brDate = runCatching { LocalDate.parse(req.targetDate).format(BR_DATE_FMT) }
                                .getOrDefault(req.targetDate)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$brDate • -${DurationFormatter.formatUnsignedMinutes(req.requestedMinutes)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = req.justification,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onDeleteCompensation(req.id)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remover agendamento"
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigateToSchedule()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null)
                        Text(
                            text = " Agendar no Calendário",
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
            }
        }

        // 3. RESUMO LIMPO DOS ESPELHOS IMPORTADOS
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Espelhos Importados (${uiState.sheets.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (uiState.sheets.isEmpty()) {
                    OutlinedButton(onClick = onNavigateToImport) {
                        Text("Importar PDF")
                    }
                }
            }
        }

        items(uiState.sheets, key = { it.referenceYearMonth }) { sheet ->
            CompactMonthCard(
                sheet = sheet,
                isExpanded = uiState.expandedYearMonth == sheet.referenceYearMonth,
                onToggleExpand = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMonth(sheet.referenceYearMonth)
                },
                onDelete = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDeleteMonth(sheet.referenceYearMonth)
                }
            )
        }
    }
}

@Composable
private fun CompactMonthCard(
    sheet: TimeCardSheet,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit
) {
    val v154 = sheet.minutesForVerba(VerbaCode.V154)
    val d036 = sheet.minutesForVerba(VerbaCode.D036)
    val c502 = sheet.minutesForVerba(VerbaCode.C502)
    val net = v154 - d036 - c502
    val isPositive = net >= 0
    val scaleCode = sheet.schedules.firstOrNull()?.scaleCode ?: "P1383"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mês ${sheet.referenceYearMonth}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Escala $scaleCode (${sheet.employee.weeklyContractHours}h) • Extra +${DurationFormatter.formatUnsignedMinutes(v154)} | Débito -${DurationFormatter.formatUnsignedMinutes(d036 + c502)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (isPositive) EmeraldCreditContainerLight else AmberDebitContainerLight,
                    contentColor = if (isPositive) EmeraldCreditLight else AmberDebitLight,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = DurationFormatter.formatSignedMinutes(net),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Detalhes"
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Batidas registradas (${sheet.dailyPunches.size} dias)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir mês")
                        }
                    }
                    sheet.dailyPunches.forEach { punch ->
                        val times = punch.allPunches.joinToString("  ").ifEmpty { "—" }
                        val obs = if (punch.observation.isNotBlank()) " (${punch.observation})" else ""
                        Text(
                            text = "${punch.date} ${punch.dayOfWeek} [${punch.dayType}]  $times$obs",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
