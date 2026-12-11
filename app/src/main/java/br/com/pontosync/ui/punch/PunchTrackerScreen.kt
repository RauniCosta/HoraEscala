package br.com.pontosync.ui.punch

import android.Manifest
import android.os.Build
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.pontosync.data.reminder.PunchReminderNotificationHelper
import br.com.pontosync.domain.model.DailyPunchTrackingSummary
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.NextPunchReminder
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.ScheduledPunchSlot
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
    onSetRemindersEnabled: (Boolean) -> Unit,
    onSetScaleCode: (String) -> Unit,
    onSetLeadMinutes: (Int) -> Unit,
    onSetSkipHolidays: (Boolean) -> Unit,
    onSetSkipCompensations: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onToggleExpandDay: (String) -> Unit,
    onClearPortalBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showPortalDialog by remember { mutableStateOf(false) }

    if (openPortalInitially && !showPortalDialog) {
        showPortalDialog = true
        onConsumedInitialPortalOpen()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSetRemindersEnabled(true)
        } else {
            onSetRemindersEnabled(false)
        }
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
                onImportPdf = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    openReceiptPdfLauncher.launch(arrayOf("application/pdf"))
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

        uiState.todayTracking?.let { today ->
            item {
                TodayScaleTrackingSection(today = today)
            }
        }

        item {
            ReminderSettingsSection(
                config = uiState.config,
                nextReminder = uiState.nextReminder,
                onToggleEnabled = { enable ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !PunchReminderNotificationHelper.hasNotificationPermission(context)
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSetRemindersEnabled(enable)
                    }
                },
                onSelectScale = { scale ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetScaleCode(scale)
                },
                onSelectLeadMinutes = { mins ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetLeadMinutes(mins)
                },
                onToggleSkipHolidays = onSetSkipHolidays,
                onToggleSkipCompensations = onSetSkipCompensations,
                onSendTestNotification = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !PunchReminderNotificationHelper.hasNotificationPermission(context)
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSendTestNotification()
                    }
                }
            )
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
    onImportPdf: () -> Unit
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
                todayTracking == null -> "Marque no PontoWeb e colete seus comprovantes automaticamente."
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
                if (nextReminder != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = palette.credit,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Próximo alerta: ${HumanDateFormatter.formatShortDate(nextReminder.expectedIsoDate)} às ${nextReminder.triggerTimeFormatted} (${nextReminder.slotLabel.title} ${nextReminder.expectedTimeFormatted})",
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = palette.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Abra o PontoWeb aqui dentro para coletar o comprovante assim que bater o ponto.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                PrimaryInkButton(
                    text = "Marcar ponto no PontoWeb",
                    icon = Icons.Outlined.Fingerprint,
                    onClick = onOpenPortal
                )

                TextButton(
                    onClick = onImportPdf,
                    enabled = !isImporting,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (isImporting) "Importando PDF..." else "Importar PDF de comprovantes",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(start = 6.dp)
                    )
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
                    horizontalArrangement = Arrangement.SpaceBetween,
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
private fun ReminderSettingsSection(
    config: PunchReminderConfig,
    nextReminder: NextPunchReminder?,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectScale: (String) -> Unit,
    onSelectLeadMinutes: (Int) -> Unit,
    onToggleSkipHolidays: (Boolean) -> Unit,
    onToggleSkipCompensations: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(title = "Notificações da escala")
        EditorialSheet {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Alertar nos horários de marcação",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Notifica entrada, intervalo, retorno e saída da escala.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onActionPrimary,
                        checkedTrackColor = palette.actionPrimary
                    )
                )
            }

            EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Escala ativa",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("P1383" to "P1383 · 30h", "P0032" to "P0032 · 16h").forEach { (code, label) ->
                        val selected = config.scaleCode.equals(code, ignoreCase = true)
                        Surface(
                            onClick = { onSelectScale(code) },
                            color = if (selected) palette.actionPrimary else palette.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) palette.actionPrimary else palette.hairline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.onActionPrimary else palette.inkSecondary
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Antecedência do alerta",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PunchReminderConfig.LEAD_MINUTE_OPTIONS.forEach { mins ->
                        val selected = config.leadMinutes == mins
                        Surface(
                            onClick = { onSelectLeadMinutes(mins) },
                            color = if (selected) palette.actionPrimary else palette.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) palette.actionPrimary else palette.hairline)
                        ) {
                            Text(
                                text = if (mins == 0) "No horário" else "$mins min antes",
                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                color = if (selected) palette.onActionPrimary else palette.inkSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))

            CompactToggleRow(
                title = "Pular feriados cadastrados",
                checked = config.skipHolidays,
                onCheckedChange = onToggleSkipHolidays
            )
            EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
            CompactToggleRow(
                title = "Pular dias com compensação agendada",
                checked = config.skipCompensations,
                onCheckedChange = onToggleSkipCompensations
            )

            EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (nextReminder != null) {
                        "Agendado: ${HumanDateFormatter.formatShortDate(nextReminder.expectedIsoDate)} · ${nextReminder.triggerTimeFormatted}"
                    } else if (config.enabled) {
                        "Sem batidas futuras nos próximos 14 dias."
                    } else {
                        "Ative para receber alertas."
                    },
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                    color = palette.inkMuted,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onSendTestNotification,
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text(
                        text = "Testar alerta",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onActionPrimary,
                checkedTrackColor = palette.actionPrimary
            )
        )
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
                    text = "Nenhum comprovante salvo ainda. Marque pelo PontoWeb acima ou importe um PDF de comprovantes para começar o controle.",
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
