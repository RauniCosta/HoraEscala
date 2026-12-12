package br.com.pontosync.ui.punch

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.DailyPunchTrackingSummary
import br.com.pontosync.domain.model.DetectedMonthDeviation
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.NextPunchReminder
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.ScheduledPunchSlot
import br.com.pontosync.domain.usecase.JustificationRulesEngine
import br.com.pontosync.ui.components.EditorialHairline
import br.com.pontosync.ui.components.EditorialSectionHeader
import br.com.pontosync.ui.components.EditorialSheet
import br.com.pontosync.ui.components.EditorialStatusBanner
import br.com.pontosync.ui.components.HumanDateFormatter
import br.com.pontosync.ui.components.ImpeccableMotion
import br.com.pontosync.ui.components.PrimaryInkButton
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import br.com.pontosync.ui.theme.TabularNumberStyle

@Composable
fun PunchTrackerScreen(
    uiState: PunchTrackerUiState,
    openPortalInitially: Boolean,
    onConsumedInitialPortalOpen: () -> Unit,
    onImportReceiptPdfBytes: (ByteArray, PunchReceiptSource) -> Unit,
    onCaptureReceiptText: (String, PunchReceiptSource) -> Unit,
    onDeleteReceipt: (String) -> Unit,
    onToggleExpandDay: (String) -> Unit,
    onToggleExpandDeviation: (String) -> Unit,
    onSavePreJustification: (String, JustificationType, String, String, String) -> Unit,
    onClearPortalBanner: () -> Unit,
    onNavigateToCentral: () -> Unit,
    onNavigateToJustify: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showPortalDialog by remember { mutableStateOf(false) }

    if (openPortalInitially && !showPortalDialog) {
        showPortalDialog = true
        onConsumedInitialPortalOpen()
    }

    val openReceiptPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.let { bytes ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onImportReceiptPdfBytes(bytes, PunchReceiptSource.PDF_IMPORT)
            }
        }
    }

    if (showPortalDialog) {
        PontoWebPortalDialog(
            portalUrl = uiState.config.portalUrl,
            captureBannerMessage = uiState.portalCaptureBanner,
            onCaptureReceiptText = { text ->
                onCaptureReceiptText(text, PunchReceiptSource.WEBVIEW_AUTO)
            },
            onCaptureReceiptPdfBytes = { bytes ->
                onImportReceiptPdfBytes(bytes, PunchReceiptSource.WEBVIEW_DOWNLOAD)
            },
            onDismiss = {
                showPortalDialog = false
                onClearPortalBanner()
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            PunchHeroHeader(
                todayTracking = uiState.todayTracking,
                config = uiState.config,
                nextReminder = uiState.nextReminder,
                isImporting = uiState.isImporting,
                onOpenPortal = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClearPortalBanner()
                    showPortalDialog = true
                },
                onOpenExternalBrowser = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uiState.config.portalUrl))
                    runCatching { context.startActivity(intent) }
                },
                onImportPdf = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    openReceiptPdfLauncher.launch(arrayOf("application/pdf"))
                },
                onOpenAlertSettings = onNavigateToCentral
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

        uiState.todayTracking?.let { today ->
            item {
                TodayScaleTrackingSection(today = today)
            }
        }

        if (uiState.monthDeviations.isNotEmpty()) {
            item {
                MonthDeviationsPreJustificationSection(
                    deviations = uiState.monthDeviations,
                    expandedIso = uiState.expandedDeviationIso,
                    onToggleExpand = { iso ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleExpandDeviation(iso)
                    },
                    onSavePreJustification = onSavePreJustification,
                    onNavigateToJustify = onNavigateToJustify
                )
            }
        }

        item {
            CollectedReceiptsHistorySection(
                dailyHistory = uiState.dailyHistory,
                totalReceiptsCount = uiState.totalReceiptsCount,
                expandedDayIso = uiState.expandedDayIso,
                onToggleExpand = { iso ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleExpandDay(iso)
                },
                onDeleteReceipt = onDeleteReceipt
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PunchHeroHeader(
    todayTracking: DailyPunchTrackingSummary?,
    config: PunchReminderConfig,
    nextReminder: NextPunchReminder?,
    isImporting: Boolean,
    onOpenPortal: () -> Unit,
    onOpenExternalBrowser: () -> Unit,
    onImportPdf: () -> Unit,
    onOpenAlertSettings: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Controle de ponto",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.inkPrimary
            )
            val subtitle = when {
                todayTracking == null -> "Marque no PontoWeb e prepare suas justificativas no mesmo dia."
                !todayTracking.isWorkDay -> "${todayTracking.dayNamePt} · ${todayTracking.offReason ?: "Sem expediente"}."
                todayTracking.isAllExpectedCollected -> "Todas as ${todayTracking.totalExpectedCount} marcações de hoje coletadas."
                else -> "Escala ${config.scaleCode} · ${todayTracking.collectedExpectedCount}/${todayTracking.totalExpectedCount} marcações coletadas hoje."
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                color = palette.inkSecondary
            )
        }

        EditorialSheet {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAlertSettings),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (nextReminder != null) Icons.Outlined.NotificationsActive else Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = if (nextReminder != null) palette.credit else palette.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (nextReminder != null) {
                                "Alerta: ${HumanDateFormatter.formatShortDate(nextReminder.expectedIsoDate)} às ${nextReminder.triggerTimeFormatted} (${nextReminder.slotLabel.title})"
                            } else {
                                "Alertas de escala desativados — toque para configurar"
                            },
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Medium,
                            color = if (nextReminder != null) palette.inkPrimary else palette.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Configurar alertas na Central",
                        tint = palette.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                PrimaryInkButton(
                    text = "Marcar ponto no PontoWeb",
                    icon = Icons.Outlined.Fingerprint,
                    onClick = onOpenPortal
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onOpenExternalBrowser) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Abrir no Chrome",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(start = 5.dp)
                        )
                    }
                    TextButton(onClick = onImportPdf, enabled = !isImporting) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isImporting) "Importando..." else "Importar PDF",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(start = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthDeviationsPreJustificationSection(
    deviations: List<DetectedMonthDeviation>,
    expandedIso: String?,
    onToggleExpand: (String) -> Unit,
    onSavePreJustification: (String, JustificationType, String, String, String) -> Unit,
    onNavigateToJustify: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val preparedCount = deviations.count { it.isPrepared }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Desvios do mês (pré-justificativa)",
            trailing = {
                TextButton(
                    onClick = onNavigateToJustify,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "$preparedCount/${deviations.size} prontos",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = if (preparedCount == deviations.size) palette.credit else palette.inkPrimary
                    )
                }
            }
        )

        EditorialSheet {
            deviations.forEachIndexed { idx, dev ->
                DeviationPreJustificationItem(
                    deviation = dev,
                    isExpanded = expandedIso == dev.isoDate,
                    onToggleExpand = { onToggleExpand(dev.isoDate) },
                    onSave = { reason, missing, balanceReason ->
                        onSavePreJustification(dev.isoDate, dev.detectedType, reason, missing, balanceReason)
                    }
                )
                if (idx < deviations.lastIndex) {
                    EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun DeviationPreJustificationItem(
    deviation: DetectedMonthDeviation,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSave: (reason: String, missingTime: String, balanceReason: String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    var reason by remember(deviation.isoDate, deviation.draft?.reason) {
        mutableStateOf(deviation.draft?.reason.orEmpty())
    }
    var missingTime by remember(deviation.isoDate, deviation.draft?.missingPunches) {
        mutableStateOf(deviation.draft?.missingPunches?.values?.firstOrNull().orEmpty())
    }
    var balanceReason by remember(deviation.isoDate, deviation.draft?.balanceReason) {
        mutableStateOf(deviation.draft?.balanceReason.orEmpty())
    }
    val presets = remember(deviation.detectedType) {
        JustificationRulesEngine.quickReasonPresets(deviation.detectedType)
    }

    val (badgeInk, badgeWash) = when (deviation.detectedType) {
        JustificationType.CREDITO -> palette.credit to palette.creditWash
        JustificationType.IMPAR -> palette.holiday to palette.holidayWash
        else -> palette.debit to palette.debitWash
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (deviation.isPrepared) palette.credit else badgeInk.copy(alpha = 0.5f),
                        shape = CircleShape
                    )
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${HumanDateFormatter.formatShortDate(deviation.isoDate)} · ${deviation.dayOfWeek}",
                        style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                        color = palette.inkPrimary
                    )
                    Box(
                        modifier = Modifier
                            .background(badgeWash, RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = deviation.detectedType.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeInk
                        )
                    }
                }
                Text(
                    text = if (deviation.draft?.reason?.isNotBlank() == true) {
                        "Pré-justificado: ${deviation.draft.reason}"
                    } else {
                        "Toque para preparar o motivo antes do PDF do RH"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (deviation.isPrepared) palette.credit else palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = deviation.formattedDelta,
                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                color = if (deviation.deltaMinutes < 0) palette.debit else palette.credit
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
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surface,
                unfocusedContainerColor = palette.surface,
                focusedBorderColor = palette.actionPrimary,
                unfocusedBorderColor = palette.hairline
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle.copy(alpha = 0.45f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (deviation.detectedType == JustificationType.IMPAR) {
                    OutlinedTextField(
                        value = missingTime,
                        onValueChange = { missingTime = it },
                        label = { Text("Horário faltante (HH:MM)") },
                        placeholder = { Text("Ex.: 13:30") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Motivo preparado") },
                    maxLines = 2,
                    colors = fieldColors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (deviation.detectedType == JustificationType.IMPAR) {
                    OutlinedTextField(
                        value = balanceReason,
                        onValueChange = { balanceReason = it },
                        label = { Text("Motivo do crédito/débito (se houver)") },
                        maxLines = 2,
                        colors = fieldColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        Surface(
                            onClick = { reason = preset },
                            color = palette.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.hairline)
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onSave(reason, missingTime, balanceReason) }) {
                        Text(
                            text = "Salvar pré-justificativa",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayScaleTrackingSection(today: DailyPunchTrackingSummary) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Hoje · ${HumanDateFormatter.formatShortDate(today.isoDate)}",
            trailing = {
                if (today.isWorkDay && today.totalExpectedCount > 0) {
                    Text(
                        text = "${today.collectedExpectedCount}/${today.totalExpectedCount}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = if (today.isAllExpectedCollected) palette.credit else palette.inkMuted
                    )
                }
            }
        )

        EditorialSheet {
            if (!today.isWorkDay) {
                Text(
                    text = "${today.dayNamePt}: ${today.offReason ?: "Sem expediente previsto na escala"}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                today.slots.forEachIndexed { index, slot ->
                    TodaySlotRow(slot = slot)
                    if (index < today.slots.lastIndex) {
                        EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }

            if (today.isOddPunchCount) {
                EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.debitWash)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Marcação ímpar hoje (${today.receipts.size} batida) — lembre-se de fechar o par.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.debit
                    )
                }
            } else if (today.workedMinutes != null) {
                val worked = DurationFormatter.formatUnsignedMinutes(today.workedMinutes)
                val delta = today.deltaMinutes ?: 0
                val deltaFormatted = DurationFormatter.formatSignedMinutes(delta)
                EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trabalhado hoje: $worked",
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                        color = palette.inkSecondary
                    )
                    Text(
                        text = deltaFormatted,
                        style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                        fontWeight = FontWeight.SemiBold,
                        color = if (delta < -10) palette.debit else palette.credit
                    )
                }
            }
        }
    }
}

@Composable
private fun TodaySlotRow(slot: ScheduledPunchSlot) {
    val palette = PontoSyncThemeDefaults.palette
    val receipt = slot.matchedReceipt
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(
                    color = if (slot.isCollected) palette.credit else palette.hairline,
                    shape = CircleShape
                )
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "${slot.slotIndex}ª · ${slot.label.title}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            Text(
                text = if (receipt != null) {
                    "Coletado às ${receipt.time} · NSR ${receipt.nsr}"
                } else {
                    "Previsto às ${slot.expectedTime}"
                },
                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                color = if (receipt != null) palette.credit else palette.inkMuted
            )
        }
        Box(
            modifier = Modifier
                .background(
                    if (slot.isCollected) palette.creditWash else palette.surfaceSubtle,
                    RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = receipt?.time ?: slot.expectedTime,
                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                fontWeight = FontWeight.SemiBold,
                color = if (slot.isCollected) palette.credit else palette.inkSecondary
            )
        }
    }
}

@Composable
private fun CollectedReceiptsHistorySection(
    dailyHistory: List<DailyPunchTrackingSummary>,
    totalReceiptsCount: Int,
    expandedDayIso: String?,
    onToggleExpand: (String) -> Unit,
    onDeleteReceipt: (String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(
            title = "Comprovantes coletados",
            trailing = {
                Text(
                    text = "$totalReceiptsCount ${if (totalReceiptsCount == 1) "registro" else "registros"}",
                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                    color = palette.inkMuted
                )
            }
        )

        EditorialSheet {
            if (dailyHistory.isEmpty()) {
                Text(
                    text = "Nenhum comprovante salvo ainda. Marque pelo PontoWeb acima ou importe um PDF de comprovantes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                dailyHistory.forEachIndexed { index, day ->
                    DayReceiptsHistoryItem(
                        day = day,
                        isExpanded = expandedDayIso == day.isoDate,
                        onToggleExpand = { onToggleExpand(day.isoDate) },
                        onDeleteReceipt = onDeleteReceipt
                    )
                    if (index < dailyHistory.lastIndex) {
                        EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayReceiptsHistoryItem(
    day: DailyPunchTrackingSummary,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDeleteReceipt: (String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val timesSummary = day.receipts.joinToString("  ") { it.time }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (day.isOddPunchCount) palette.debit else palette.credit,
                        shape = CircleShape
                    )
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${HumanDateFormatter.formatShortDate(day.isoDate)} · ${HumanDateFormatter.formatShortWeekday(day.isoDate)}",
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        color = palette.inkPrimary
                    )
                    if (day.isOddPunchCount) {
                        Box(
                            modifier = Modifier
                                .background(palette.debitWash, RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Ímpar",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.debit
                            )
                        }
                    }
                }
                Text(
                    text = timesSummary,
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (day.workedMinutes != null) {
                Text(
                    text = DurationFormatter.formatUnsignedMinutes(day.workedMinutes),
                    style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                    color = palette.inkPrimary
                )
            }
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle.copy(alpha = 0.45f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                day.receipts.forEach { receipt ->
                    ReceiptDetailRow(
                        receipt = receipt,
                        onDelete = { onDeleteReceipt(receipt.nsr) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiptDetailRow(
    receipt: PunchReceipt,
    onDelete: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${receipt.time} · NSR ${receipt.nsr}",
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
                val meta = buildList {
                    if (receipt.inpi.isNotBlank()) add("INPI ${receipt.inpi}")
                    if (receipt.shortHash.isNotBlank()) add("Hash ${receipt.shortHash}")
                    add(receipt.source.label)
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                    color = palette.inkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remover comprovante",
                    tint = palette.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
