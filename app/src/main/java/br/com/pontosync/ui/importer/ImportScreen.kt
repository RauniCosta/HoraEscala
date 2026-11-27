package br.com.pontosync.ui.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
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

@Composable
fun ImportScreen(
    uiState: ImportUiState,
    onImportPdfBytes: (ByteArray) -> Unit,
    onImportAllSamples: () -> Unit,
    onToggleInspectMonth: (String) -> Unit,
    onDeleteMonth: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.let { bytes ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onImportPdfBytes(bytes)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. UM ÚNICO BOTÃO PRIMÁRIO DE IMPORTAÇÃO
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Importar Espelho de Ponto",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Selecione o arquivo PDF mensal do espelho de ponto para extrair automaticamente as batidas, escala e saldo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (uiState.isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pdfPickerLauncher.launch(arrayOf("application/pdf"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Text(
                            text = " Selecionar PDF do Espelho de Ponto",
                            modifier = Modifier.padding(start = 8.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (uiState.importedSheets.isEmpty()) {
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onImportAllSamples()
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Ou carregar os 5 espelhos de exemplo (05/2026 a 09/2026)")
                        }
                    }
                }
            }
        }

        // 2. FEEDBACK DE IMPORTAÇÃO
        uiState.statusMessage?.let { msg ->
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (uiState.isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            EmeraldCreditContainerLight
                        }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircleOutline,
                            contentDescription = null,
                            tint = if (uiState.isError) MaterialTheme.colorScheme.error else EmeraldCreditLight
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (uiState.isError) MaterialTheme.colorScheme.onErrorContainer else EmeraldCreditLight,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 3. CONFERÊNCIA DO QUE FOI IMPORTADO
        item {
            Text(
                text = "Conferência dos Espelhos Importados (${uiState.importedSheets.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (uiState.importedSheets.isEmpty()) {
            item {
                Text(
                    text = "Nenhum espelho importado ainda. Toque no botão acima para selecionar um PDF.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(uiState.importedSheets, key = { it.referenceYearMonth }) { sheet ->
                ImportedSheetConferenceCard(
                    sheet = sheet,
                    isExpanded = uiState.expandedYearMonth == sheet.referenceYearMonth,
                    onToggleExpand = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleInspectMonth(sheet.referenceYearMonth)
                    },
                    onDelete = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDeleteMonth(sheet.referenceYearMonth)
                    }
                )
            }
        }
    }
}

@Composable
private fun ImportedSheetConferenceCard(
    sheet: TimeCardSheet,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit
) {
    val v003 = sheet.minutesForVerba(VerbaCode.V003)
    val v154 = sheet.minutesForVerba(VerbaCode.V154)
    val d036 = sheet.minutesForVerba(VerbaCode.D036)
    val c502 = sheet.minutesForVerba(VerbaCode.C502)
    val net = v154 - d036 - c502
    val isPositive = net >= 0
    val scaleCode = sheet.schedules.firstOrNull()?.scaleCode ?: "P1383"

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Competência ${sheet.referenceYearMonth}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${sheet.employee.employeeName} • Escala $scaleCode (${sheet.employee.weeklyContractHours}h)",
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
                        text = "Saldo ${DurationFormatter.formatSignedMinutes(net)}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // Resumo objetivo de conferência em linha
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ConferenceMetricItem("Trabalhado (V003)", DurationFormatter.formatUnsignedMinutes(v003))
                ConferenceMetricItem("Extras (+V154)", "+${DurationFormatter.formatUnsignedMinutes(v154)}")
                ConferenceMetricItem("Atrasos (-D036)", "-${DurationFormatter.formatUnsignedMinutes(d036)}")
                ConferenceMetricItem("Compens. (-C502)", "-${DurationFormatter.formatUnsignedMinutes(c502)}")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                    Text(if (isExpanded) "Ocultar batidas (${sheet.dailyPunches.size} dias)" else "Conferir batidas (${sheet.dailyPunches.size} dias)")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remover espelho")
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    sheet.dailyPunches.forEach { punch ->
                        val times = punch.allPunches.joinToString("  ").ifEmpty { "—" }
                        val obs = if (punch.observation.isNotBlank()) " • ${punch.observation}" else ""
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

@Composable
private fun ConferenceMetricItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
