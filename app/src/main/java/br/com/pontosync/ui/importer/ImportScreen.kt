package br.com.pontosync.ui.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.VerbaCode
import br.com.pontosync.ui.components.EditorialHairline
import br.com.pontosync.ui.components.EditorialSectionHeader
import br.com.pontosync.ui.components.EditorialSheet
import br.com.pontosync.ui.components.EditorialStatusBanner
import br.com.pontosync.ui.components.HumanDateFormatter
import br.com.pontosync.ui.components.ImpeccableMotion
import br.com.pontosync.ui.components.PrimaryInkButton
import br.com.pontosync.ui.components.PunchLogList
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import br.com.pontosync.ui.theme.TabularNumberStyle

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
    val palette = PontoSyncThemeDefaults.palette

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
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Espelhos de ponto",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.inkPrimary
                )
                Text(
                    text = "Leitura local de PDFs com extração automática de batidas, escala e verbas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
        }

        item {
            PdfImportDropzone(
                isLoading = uiState.isLoading,
                showDemoOption = uiState.importedSheets.isEmpty(),
                onSelectPdf = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                },
                onImportSamples = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onImportAllSamples()
                }
            )
        }

        uiState.statusMessage?.let { msg ->
            item {
                EditorialStatusBanner(
                    message = msg,
                    isError = uiState.isError,
                    icon = if (uiState.isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle
                )
            }
        }

        item {
            ImportedConferenceSection(
                sheets = uiState.importedSheets,
                expandedYearMonth = uiState.expandedYearMonth,
                onToggleInspect = { ym ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleInspectMonth(ym)
                },
                onDeleteMonth = { ym ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDeleteMonth(ym)
                }
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PdfImportDropzone(
    isLoading: Boolean,
    showDemoOption: Boolean,
    onSelectPdf: () -> Unit,
    onImportSamples: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val borderColor = palette.inkMuted.copy(alpha = 0.45f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface, RoundedCornerShape(14.dp))
            .drawBehind {
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                )
            }
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(palette.surfaceSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = palette.inkPrimary,
                modifier = Modifier.size(22.dp)
            )
        }

        Text(
            text = "Arquivo PDF mensal do espelho de ponto",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary
        )

        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = palette.inkPrimary,
                trackColor = palette.surfaceSubtle
            )
        }

        PrimaryInkButton(
            text = "Selecionar PDF",
            icon = Icons.Outlined.UploadFile,
            onClick = onSelectPdf,
            enabled = !isLoading
        )

        if (showDemoOption) {
            TextButton(onClick = onImportSamples) {
                Text(
                    text = "Carregar 5 espelhos de exemplo (mai–set 2026)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary
                )
            }
        }
    }
}

@Composable
private fun ImportedConferenceSection(
    sheets: List<TimeCardSheet>,
    expandedYearMonth: String?,
    onToggleInspect: (String) -> Unit,
    onDeleteMonth: (String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Conferência dos espelhos",
            trailing = {
                if (sheets.isNotEmpty()) {
                    Text(
                        text = "${sheets.size} ${if (sheets.size == 1) "arquivo" else "arquivos"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkMuted
                    )
                }
            }
        )

        EditorialSheet {
            if (sheets.isEmpty()) {
                Text(
                    text = "Os espelhos importados aparecerão aqui com todas as verbas e batidas para conferência.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                sheets.forEachIndexed { index, sheet ->
                    ImportedSheetConferenceRow(
                        sheet = sheet,
                        isExpanded = expandedYearMonth == sheet.referenceYearMonth,
                        onToggleExpand = { onToggleInspect(sheet.referenceYearMonth) },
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
private fun ImportedSheetConferenceRow(
    sheet: TimeCardSheet,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val v003 = sheet.minutesForVerba(VerbaCode.V003)
    val v154 = sheet.minutesForVerba(VerbaCode.V154)
    val d036 = sheet.minutesForVerba(VerbaCode.D036)
    val c502 = sheet.minutesForVerba(VerbaCode.C502)
    val net = v154 - d036 - c502
    val scaleCode = sheet.schedules.firstOrNull()?.scaleCode ?: "P1383"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = HumanDateFormatter.formatYearMonth(sheet.referenceYearMonth),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = "${sheet.employee.employeeName} · $scaleCode (${sheet.employee.weeklyContractHours}h)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
            Text(
                text = DurationFormatter.formatSignedMinutes(net),
                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                color = if (net >= 0) palette.credit else palette.debit
            )
        }

        ConferenceMetricsGrid(v003 = v003, v154 = v154, d036 = d036, c502 = c502)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isExpanded) {
                        "Ocultar batidas (${sheet.dailyPunches.size} dias)"
                    } else {
                        "Conferir batidas (${sheet.dailyPunches.size} dias)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkPrimary
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remover espelho",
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorialHairline()
                PunchLogList(punches = sheet.dailyPunches)
            }
        }
    }
}

@Composable
private fun ConferenceMetricsGrid(
    v003: Int,
    v154: Int,
    d036: Int,
    c502: Int
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ConferenceMetricCell(
                label = "Trabalhado · V003",
                value = DurationFormatter.formatUnsignedMinutes(v003),
                modifier = Modifier.weight(1f)
            )
            ConferenceMetricCell(
                label = "Extras · V154",
                value = "+${DurationFormatter.formatUnsignedMinutes(v154)}",
                valueColor = palette.credit,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ConferenceMetricCell(
                label = "Atrasos · D036",
                value = "-${DurationFormatter.formatUnsignedMinutes(d036)}",
                valueColor = if (d036 > 0) palette.debit else palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            ConferenceMetricCell(
                label = "Compensado · C502",
                value = "-${DurationFormatter.formatUnsignedMinutes(c502)}",
                valueColor = if (c502 > 0) palette.scheduled else palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ConferenceMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = PontoSyncThemeDefaults.palette.inkPrimary
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.merge(TabularNumberStyle),
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}
