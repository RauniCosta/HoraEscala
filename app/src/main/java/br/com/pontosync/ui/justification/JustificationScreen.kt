package br.com.pontosync.ui.justification

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationRow
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.usecase.CoordinatorSharePayload
import br.com.pontosync.domain.usecase.JustificationRulesEngine
import br.com.pontosync.ui.components.EditorialHairline
import br.com.pontosync.ui.components.EditorialSectionHeader
import br.com.pontosync.ui.components.EditorialSheet
import br.com.pontosync.ui.components.EditorialStatusBanner
import br.com.pontosync.ui.components.HumanDateFormatter
import br.com.pontosync.ui.components.ImpeccableMotion
import br.com.pontosync.ui.components.PrimaryInkButton
import br.com.pontosync.ui.share.CoordinatorIntentHelper
import br.com.pontosync.ui.theme.PontoSyncPalette
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import br.com.pontosync.ui.theme.TabularNumberStyle
import java.time.LocalDate

@Composable
fun JustificationScreen(
    uiState: JustificationUiState,
    onImportPdfBytes: (ByteArray) -> Unit,
    onChangeFillDate: (Long) -> Unit,
    onToggleExpandRow: (String) -> Unit,
    onUpdateReason: (String, String) -> Unit,
    onUpdateMissingPunch: (String, Int, String) -> Unit,
    onToggleMissingPunchSlot: (String, Int) -> Unit,
    onUpdateSenderName: (String) -> Unit,
    onUpdateRecipientEmail: (String) -> Unit,
    onExportPdf: ((ByteArray, String, CoordinatorSharePayload) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var pendingSaveBytes by remember { mutableStateOf<ByteArray?>(null) }

    val openPdfLauncher = rememberLauncherForActivityResult(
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

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingSaveBytes
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }
            pendingSaveBytes = null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (uiState.document == null) {
            item {
                JustificationEmptyHeader()
            }
            item {
                JustificationDropzone(
                    isLoading = uiState.isLoading,
                    onSelectPdf = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        openPdfLauncher.launch(arrayOf("application/pdf"))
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
                JustificationRulesCard()
            }
        } else {
            item {
                JustificationLoadedHeader(
                    uiState = uiState,
                    onReplacePdf = { openPdfLauncher.launch(arrayOf("application/pdf")) }
                )
            }
            item {
                FillDateSelectorBar(
                    fillDateIso = uiState.fillDateIso,
                    onPreviousDay = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChangeFillDate(-1)
                    },
                    onNextDay = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChangeFillDate(1)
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
                RequiredJustificationsSection(
                    document = uiState.document,
                    requiredRows = uiState.requiredRows,
                    fillDate = uiState.fillDate,
                    expandedRowDate = uiState.expandedRowDate,
                    onToggleExpand = { iso ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleExpandRow(iso)
                    },
                    onUpdateReason = onUpdateReason,
                    onUpdateMissingPunch = onUpdateMissingPunch,
                    onToggleMissingPunchSlot = onToggleMissingPunchSlot
                )
            }
            if (uiState.ignoredFutureAbsences.isNotEmpty()) {
                item {
                    IgnoredFutureAbsencesSection(rows = uiState.ignoredFutureAbsences)
                }
            }
            item {
                JustificationEmailSenderSection(
                    senderName = uiState.senderName,
                    recipientEmail = uiState.recipientEmail,
                    onUpdateSenderName = onUpdateSenderName,
                    onUpdateRecipientEmail = onUpdateRecipientEmail
                )
            }
            item {
                ExportJustificationActions(
                    completedCount = uiState.validation.completedCount,
                    requiredCount = uiState.validation.requiredCount,
                    isExporting = uiState.isExporting,
                    onShareFilled = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExportPdf { bytes, fileName, emailPayload ->
                            CoordinatorIntentHelper.shareFilledJustificationPdf(
                                context = context,
                                pdfBytes = bytes,
                                fileName = fileName,
                                emailPayload = emailPayload
                            )
                        }
                    },
                    onSaveToDevice = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExportPdf { bytes, fileName, _ ->
                            pendingSaveBytes = bytes
                            savePdfLauncher.launch(fileName)
                        }
                    }
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun JustificationEmptyHeader() {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Justificativa de ponto",
            style = MaterialTheme.typography.headlineSmall,
            color = palette.inkPrimary
        )
        Text(
            text = "Carregue o relatório enviado pelo RH para preencher os motivos e gerar o PDF pronto.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary
        )
    }
}

@Composable
private fun JustificationDropzone(
    isLoading: Boolean,
    onSelectPdf: () -> Unit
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
            text = "Relatório de Justificativa de Ponto (PDF do RH)",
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
            text = "Selecionar PDF do RH",
            icon = Icons.Outlined.UploadFile,
            onClick = onSelectPdf,
            enabled = !isLoading
        )
    }
}

@Composable
private fun JustificationRulesCard() {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(title = "Regras aplicadas automaticamente")
        EditorialSheet {
            RuleSummaryRow(
                tag = "Crédito / Débito",
                tagColor = palette.credit,
                tagWash = palette.creditWash,
                description = "Exige justificativa preenchida no campo Motivo."
            )
            EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
            RuleSummaryRow(
                tag = "Ímpar",
                tagColor = palette.holiday,
                tagWash = palette.holidayWash,
                description = "Exige o Motivo e a(s) marcação(ões) faltante(s) (1ªMar a 8ªMar)."
            )
            EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
            RuleSummaryRow(
                tag = "Falta",
                tagColor = palette.debit,
                tagWash = palette.debitWash,
                description = "Justificada apenas quando anterior à data de preenchimento; faltas futuras são ignoradas."
            )
        }
    }
}

@Composable
private fun RuleSummaryRow(
    tag: String,
    tagColor: Color,
    tagWash: Color,
    description: String
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .background(tagWash, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = tagColor
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary
        )
    }
}

@Composable
private fun JustificationLoadedHeader(
    uiState: JustificationUiState,
    onReplacePdf: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val doc = uiState.document ?: return
    val ratio = if (uiState.validation.requiredCount > 0) {
        uiState.validation.completedCount.toFloat() / uiState.validation.requiredCount.toFloat()
    } else {
        1f
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Justificativa de ponto",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.inkPrimary
                )
                if (doc.periodLabel.isNotBlank()) {
                    Text(
                        text = doc.periodLabel,
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                        color = palette.inkSecondary
                    )
                }
            }
            TextButton(
                onClick = onReplacePdf,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Trocar PDF",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkSecondary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (uiState.validation.isReadyToExport) {
                    "Todas as justificativas preenchidas"
                } else {
                    "${uiState.validation.pendingCount} pendente(s) para preencher"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (uiState.validation.isReadyToExport) palette.credit else palette.inkSecondary
            )
            Text(
                text = "${uiState.validation.completedCount}/${uiState.validation.requiredCount}",
                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                color = palette.inkPrimary
            )
        }

        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp),
            color = if (uiState.validation.isReadyToExport) palette.credit else palette.actionPrimary,
            trackColor = palette.surfaceSubtle
        )
    }
}

@Composable
private fun FillDateSelectorBar(
    fillDateIso: String,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    EditorialSheet {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Data de preenchimento",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Text(
                    text = HumanDateFormatter.formatBrDate(fillDateIso),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    color = palette.inkPrimary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviousDay) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Dia anterior",
                        tint = palette.inkPrimary
                    )
                }
                IconButton(onClick = onNextDay) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Próximo dia",
                        tint = palette.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun RequiredJustificationsSection(
    document: JustificationDocument,
    requiredRows: List<JustificationRow>,
    fillDate: LocalDate,
    expandedRowDate: String?,
    onToggleExpand: (String) -> Unit,
    onUpdateReason: (String, String) -> Unit,
    onUpdateMissingPunch: (String, Int, String) -> Unit,
    onToggleMissingPunchSlot: (String, Int) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Dias a justificar",
            trailing = {
                Text(
                    text = "${requiredRows.size} ${if (requiredRows.size == 1) "dia" else "dias"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
            }
        )

        EditorialSheet {
            if (requiredRows.isEmpty()) {
                Text(
                    text = "Nenhuma ocorrência exige justificativa para esta data de preenchimento.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                requiredRows.forEachIndexed { index, row ->
                    JustificationRowEditorItem(
                        row = row,
                        document = document,
                        isComplete = JustificationRulesEngine.isRowComplete(row, fillDate),
                        isExpanded = expandedRowDate == row.isoDate,
                        onToggleExpand = { onToggleExpand(row.isoDate) },
                        onUpdateReason = { text -> onUpdateReason(row.isoDate, text) },
                        onUpdateMissingPunch = { slot, value -> onUpdateMissingPunch(row.isoDate, slot, value) },
                        onToggleMissingPunchSlot = { slot -> onToggleMissingPunchSlot(row.isoDate, slot) }
                    )
                    if (index < requiredRows.lastIndex) {
                        EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

private fun resolveTypeBadgeColors(
    type: JustificationType,
    palette: PontoSyncPalette
): Pair<Color, Color> = when (type) {
    JustificationType.CREDITO -> palette.credit to palette.creditWash
    JustificationType.DEBITO -> palette.debit to palette.debitWash
    JustificationType.IMPAR -> palette.holiday to palette.holidayWash
    JustificationType.FALTA -> palette.debit to palette.debitWash
    JustificationType.NONE -> palette.inkSecondary to palette.surfaceSubtle
}

@Composable
private fun JustificationRowEditorItem(
    row: JustificationRow,
    document: JustificationDocument,
    isComplete: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onUpdateReason: (String) -> Unit,
    onUpdateMissingPunch: (Int, String) -> Unit,
    onToggleMissingPunchSlot: (Int) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val (badgeInk, badgeWash) = resolveTypeBadgeColors(row.type, palette)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (isComplete) palette.credit else badgeInk.copy(alpha = 0.4f),
                        shape = CircleShape
                    )
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${HumanDateFormatter.formatShortDate(row.isoDate)} · ${row.dayOfWeek}",
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        color = palette.inkPrimary
                    )
                    Box(
                        modifier = Modifier
                            .background(badgeWash, RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = row.type.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeInk
                        )
                    }
                }
                val punchesSummary = row.registeredPunches.joinToString("  ").ifEmpty { "Sem marcações" }
                Text(
                    text = if (row.reason.isNotBlank()) row.reason else punchesSummary,
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                    color = if (row.reason.isNotBlank()) palette.inkPrimary else palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = row.dayBalance,
                style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                fontWeight = FontWeight.SemiBold,
                color = if (row.dayBalance.startsWith("-")) palette.debit else palette.credit
            )
            Icon(
                imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = palette.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(tween(ImpeccableMotion.STANDARD_MS, easing = ImpeccableMotion.StandardEasing)) +
                fadeIn(tween(ImpeccableMotion.FAST_MS)),
            exit = shrinkVertically(tween(ImpeccableMotion.FAST_MS, easing = ImpeccableMotion.StandardEasing)) +
                fadeOut(tween(ImpeccableMotion.FAST_MS))
        ) {
            JustificationRowExpandedForm(
                row = row,
                document = document,
                onUpdateReason = onUpdateReason,
                onUpdateMissingPunch = onUpdateMissingPunch,
                onToggleMissingPunchSlot = onToggleMissingPunchSlot
            )
        }
    }
}

@Composable
private fun JustificationRowExpandedForm(
    row: JustificationRow,
    document: JustificationDocument,
    onUpdateReason: (String) -> Unit,
    onUpdateMissingPunch: (Int, String) -> Unit,
    onToggleMissingPunchSlot: (Int) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val presets = remember(row.type) { JustificationRulesEngine.quickReasonPresets(row.type) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceSubtle.copy(alpha = 0.45f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (row.registeredPunches.isNotEmpty()) {
            Text(
                text = "Registrado no ponto: ${row.registeredPunches.joinToString("  ")}",
                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                color = palette.inkSecondary
            )
        }

        if (row.type == JustificationType.IMPAR) {
            ImparMissingPunchesEditor(
                row = row,
                document = document,
                onUpdateMissingPunch = onUpdateMissingPunch,
                onToggleSlot = onToggleMissingPunchSlot
            )
        }

        OutlinedTextField(
            value = row.reason,
            onValueChange = onUpdateReason,
            label = { Text("Motivo (vai para o campo Motivo do PDF)") },
            placeholder = {
                Text(
                    text = when (row.type) {
                        JustificationType.CREDITO -> "Ex.: Demanda extra de atendimento"
                        JustificationType.DEBITO -> "Ex.: Alteração pontual de horário"
                        JustificationType.IMPAR -> "Ex.: Esquecimento de registro no ponto"
                        JustificationType.FALTA -> "Ex.: Carta de compensação / atestado"
                        JustificationType.NONE -> ""
                    }
                )
            },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 2,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surface,
                unfocusedContainerColor = palette.surface,
                focusedBorderColor = palette.actionPrimary,
                unfocusedBorderColor = palette.hairline
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { preset ->
                Surface(
                    onClick = { onUpdateReason(preset) },
                    color = palette.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.hairline)
                ) {
                    Text(
                        text = preset,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImparMissingPunchesEditor(
    row: JustificationRow,
    document: JustificationDocument,
    onUpdateMissingPunch: (Int, String) -> Unit,
    onToggleSlot: (Int) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val expected = remember(row.isoDate, document) {
        JustificationRulesEngine.expectedScheduleTimes(row, document)
    }
    val activeSlots = row.missingPunches.keys.sorted()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Marcação faltante (1ªMar a 8ªMar)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary
        )
        if (expected.isNotEmpty()) {
            Text(
                text = "Escala ${row.dayOfWeek}: ${expected.joinToString(" · ")}",
                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                color = palette.inkMuted
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (1..8).forEach { slot ->
                val isSelected = row.missingPunches.containsKey(slot)
                Surface(
                    onClick = { onToggleSlot(slot) },
                    color = if (isSelected) palette.actionPrimary else palette.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (isSelected) palette.actionPrimary else palette.hairline)
                ) {
                    Text(
                        text = "${slot}ªMar",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) palette.onActionPrimary else palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }

        activeSlots.forEach { slot ->
            val currentVal = row.missingPunches[slot].orEmpty()
            val expectedHint = expected.getOrNull(slot - 1) ?: "HH:MM"
            val isInvalid = currentVal.isNotBlank() && !JustificationRulesEngine.isValidTimeFormat(currentVal)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${slot}ªMar",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.holiday,
                    modifier = Modifier.width(48.dp)
                )
                OutlinedTextField(
                    value = currentVal,
                    onValueChange = { onUpdateMissingPunch(slot, it) },
                    placeholder = { Text(expectedHint) },
                    singleLine = true,
                    isError = isInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                        focusedBorderColor = palette.actionPrimary,
                        unfocusedBorderColor = palette.hairline
                    )
                )
                if (expected.getOrNull(slot - 1) != null && currentVal.isBlank()) {
                    TextButton(
                        onClick = { onUpdateMissingPunch(slot, expected[slot - 1]) },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = expected[slot - 1],
                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                            color = palette.credit
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IgnoredFutureAbsencesSection(rows: List<JustificationRow>) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EditorialSectionHeader(
            title = "Faltas futuras (não justificar)",
            trailing = {
                Text(
                    text = "${rows.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
            }
        )
        EditorialSheet(containerColor = palette.surfaceSubtle.copy(alpha = 0.55f)) {
            rows.forEachIndexed { index, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${HumanDateFormatter.formatShortDate(row.isoDate)} · ${row.dayOfWeek}",
                        style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                        color = palette.inkSecondary
                    )
                    Text(
                        text = "Ignorada (data futura)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }
                if (index < rows.lastIndex) {
                    EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun JustificationEmailSenderSection(
    senderName: String,
    recipientEmail: String,
    onUpdateSenderName: (String) -> Unit,
    onUpdateRecipientEmail: (String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    var expanded by remember { mutableStateOf(false) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.surface,
        unfocusedContainerColor = palette.surface,
        focusedBorderColor = palette.actionPrimary,
        unfocusedBorderColor = palette.hairline
    )

    EditorialSheet {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dados do envio por e-mail",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = if (recipientEmail.isNotBlank()) {
                        "Para: $recipientEmail"
                    } else {
                        "Personalizar remetente e e-mail do RH (opcional)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = palette.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(ImpeccableMotion.STANDARD_MS, easing = ImpeccableMotion.StandardEasing)) +
                fadeIn(tween(ImpeccableMotion.FAST_MS)),
            exit = shrinkVertically(tween(ImpeccableMotion.FAST_MS, easing = ImpeccableMotion.StandardEasing)) +
                fadeOut(tween(ImpeccableMotion.FAST_MS))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle.copy(alpha = 0.4f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = senderName,
                    onValueChange = onUpdateSenderName,
                    label = { Text("Seu nome") },
                    placeholder = { Text("Nome para assunto e assinatura") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = recipientEmail,
                    onValueChange = onUpdateRecipientEmail,
                    label = { Text("E-mail do RH / Coordenação") },
                    placeholder = { Text("rh@empresa.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ExportJustificationActions(
    completedCount: Int,
    requiredCount: Int,
    isExporting: Boolean,
    onShareFilled: () -> Unit,
    onSaveToDevice: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val canExport = completedCount > 0 && !isExporting
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isExporting) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = palette.inkPrimary,
                trackColor = palette.surfaceSubtle
            )
        }
        PrimaryInkButton(
            text = if (completedCount == requiredCount && requiredCount > 0) {
                "Compartilhar PDF preenchido"
            } else {
                "Compartilhar PDF ($completedCount/$requiredCount)"
            },
            icon = Icons.Outlined.Share,
            onClick = onShareFilled,
            enabled = canExport
        )
        TextButton(
            onClick = onSaveToDevice,
            enabled = canExport
        ) {
            Text(
                text = "Salvar PDF no aparelho",
                style = MaterialTheme.typography.labelLarge,
                color = if (canExport) palette.inkSecondary else palette.inkMuted
            )
        }
    }
}
