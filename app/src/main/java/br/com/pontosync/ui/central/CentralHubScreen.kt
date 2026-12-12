package br.com.pontosync.ui.central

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.pontosync.data.reminder.PunchReminderNotificationHelper
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.UserEmailProfile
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
fun CentralHubScreen(
    uiState: CentralHubUiState,
    onImportAnyPdfBytes: (ByteArray) -> Unit,
    onImportDemoTimeCards: () -> Unit,
    onToggleExpandSheet: (String) -> Unit,
    onDeleteTimeCard: (String) -> Unit,
    onSyncHolidays: () -> Unit,
    onSetRemindersEnabled: (Boolean) -> Unit,
    onSetScaleCode: (String) -> Unit,
    onSetLeadMinutes: (Int) -> Unit,
    onSetSkipHolidays: (Boolean) -> Unit,
    onSetSkipCompensations: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onSaveProfile: (UserEmailProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val palette = PontoSyncThemeDefaults.palette

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetRemindersEnabled(granted)
    }

    val openAnyPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.let { bytes ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onImportAnyPdfBytes(bytes)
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
                    text = "Central",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.inkPrimary
                )
                Text(
                    text = "Importações de arquivos, alertas de marcação e dados do seu perfil em um só lugar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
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

        // 1. IMPORTAÇÃO UNIFICADA
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(title = "Importar documentos PDF")
                EditorialSheet {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Detecta automaticamente se o PDF é Espelho de Ponto (homologa o Banco), Justificativa do RH (RVE0202R) ou Comprovantes PontoWeb.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                        if (uiState.isImporting) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = palette.inkPrimary,
                                trackColor = palette.surfaceSubtle
                            )
                        }
                        PrimaryInkButton(
                            text = "Selecionar PDF (auto-detecção)",
                            icon = Icons.Outlined.UploadFile,
                            enabled = !uiState.isImporting,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                openAnyPdfLauncher.launch(arrayOf("application/pdf"))
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${uiState.importedSheets.size} espelho(s) · ${uiState.receiptsCount} comprovante(s)",
                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                color = palette.inkMuted
                            )
                            TextButton(
                                onClick = onSyncHolidays,
                                enabled = !uiState.isSyncingHolidays
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (uiState.isSyncingHolidays) "Sincronizando..." else "Feriados (${uiState.holidaysCount})",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                        if (uiState.importedSheets.isEmpty()) {
                            TextButton(
                                onClick = onImportDemoTimeCards,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text = "Carregar 5 espelhos de exemplo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkMuted
                                )
                            }
                        }
                    }

                    if (uiState.importedSheets.isNotEmpty()) {
                        EditorialHairline()
                        uiState.importedSheets.forEachIndexed { idx, sheet ->
                            HomologatedSheetRow(
                                sheet = sheet,
                                isExpanded = uiState.expandedSheetMonth == sheet.referenceYearMonth,
                                onToggle = { onToggleExpandSheet(sheet.referenceYearMonth) },
                                onDelete = { onDeleteTimeCard(sheet.referenceYearMonth) }
                            )
                            if (idx < uiState.importedSheets.lastIndex) {
                                EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }
        }

        // 2. ALERTAS DE MARCAÇÃO
        item {
            CentralReminderSettingsCard(
                config = uiState.reminderConfig,
                nextReminderLabel = uiState.nextReminder?.let {
                    "${HumanDateFormatter.formatShortDate(it.expectedIsoDate)} às ${it.triggerTimeFormatted} (${it.slotLabel.title})"
                },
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
                onSelectScale = onSetScaleCode,
                onSelectLeadMinutes = onSetLeadMinutes,
                onToggleSkipHolidays = onSetSkipHolidays,
                onToggleSkipCompensations = onSetSkipCompensations,
                onSendTestNotification = {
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

        // 3. PERFIL COMPLETO PARA CARTAS E E-MAILS
        item {
            CentralProfileFormCard(
                initialProfile = uiState.profile,
                onSave = { updated ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSaveProfile(updated)
                }
            )
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun HomologatedSheetRow(
    sheet: TimeCardSheet,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = HumanDateFormatter.formatYearMonth(sheet.referenceYearMonth),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary
                )
                Text(
                    text = "Espelho homologado · ${sheet.dailyPunches.size} dias",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.credit
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remover espelho",
                        tint = palette.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.inkMuted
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle.copy(alpha = 0.45f))
                    .padding(14.dp)
            ) {
                PunchLogList(punches = sheet.dailyPunches)
            }
        }
    }
}

@Composable
private fun CentralReminderSettingsCard(
    config: PunchReminderConfig,
    nextReminderLabel: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectScale: (String) -> Unit,
    onSelectLeadMinutes: (Int) -> Unit,
    onToggleSkipHolidays: (Boolean) -> Unit,
    onToggleSkipCompensations: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(title = "Alertas de marcação")
        EditorialSheet {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Notificar nos horários da escala", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Text("Entrada, saída intervalo, retorno e saída.", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Escala ativa", style = MaterialTheme.typography.labelMedium, color = palette.inkMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("P1383" to "P1383 · 30h", "P0032" to "P0032 · 16h").forEach { (code, label) ->
                        val selected = config.scaleCode.equals(code, ignoreCase = true)
                        Surface(
                            onClick = { onSelectScale(code) },
                            color = if (selected) palette.actionPrimary else palette.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) palette.actionPrimary else palette.hairline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.onActionPrimary else palette.inkSecondary
                                )
                            }
                        }
                    }
                }
                Text("Antecedência", style = MaterialTheme.typography.labelMedium, color = palette.inkMuted)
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pular feriados cadastrados", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                Switch(
                    checked = config.skipHolidays,
                    onCheckedChange = onToggleSkipHolidays,
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onActionPrimary, checkedTrackColor = palette.actionPrimary)
                )
            }
            EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pular dias com compensação agendada", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                Switch(
                    checked = config.skipCompensations,
                    onCheckedChange = onToggleSkipCompensations,
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onActionPrimary, checkedTrackColor = palette.actionPrimary)
                )
            }
            EditorialHairline(modifier = Modifier.padding(horizontal = 16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = nextReminderLabel?.let { "Próximo: $it" }
                        ?: if (config.enabled) "Sem batidas futuras nos próximos 14 dias." else "Desativado",
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                    color = palette.inkMuted,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onSendTestNotification) {
                    Text("Testar alerta", style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
                }
            }
        }
    }
}

@Composable
private fun CentralProfileFormCard(
    initialProfile: UserEmailProfile,
    onSave: (UserEmailProfile) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    var name by remember(initialProfile) { mutableStateOf(initialProfile.employeeName) }
    var employeeId by remember(initialProfile) { mutableStateOf(initialProfile.employeeId) }
    var role by remember(initialProfile) { mutableStateOf(initialProfile.employeeRole) }
    var city by remember(initialProfile) { mutableStateOf(initialProfile.city) }
    var unitDept by remember(initialProfile) { mutableStateOf(initialProfile.unitDepartment) }
    var coordinatorEmail by remember(initialProfile) { mutableStateOf(initialProfile.coordinatorEmail) }
    var hrEmail by remember(initialProfile) { mutableStateOf(initialProfile.hrEmail) }
    var greeting by remember(initialProfile) { mutableStateOf(initialProfile.recipientGreeting) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.surface,
        unfocusedContainerColor = palette.surface,
        focusedBorderColor = palette.actionPrimary,
        unfocusedBorderColor = palette.hairline
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EditorialSectionHeader(title = "Perfil para cartas e e-mails")
        EditorialSheet {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome completo") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = employeeId,
                        onValueChange = { employeeId = it },
                        label = { Text("ID / Matrícula") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("Cidade") },
                        placeholder = { Text("Ex.: Franca") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1.1f)
                    )
                }
                OutlinedTextField(
                    value = unitDept,
                    onValueChange = { unitDept = it },
                    label = { Text("Unidade / Gerência / Diretoria") },
                    placeholder = { Text("Ex.: Senac Franca") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Cargo / Setor") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = coordinatorEmail,
                    onValueChange = { coordinatorEmail = it },
                    label = { Text("E-mail da Gerência / Coordenação") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hrEmail,
                    onValueChange = { hrEmail = it },
                    label = { Text("E-mail do RH") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = greeting,
                    onValueChange = { greeting = it },
                    label = { Text("Saudação padrão") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                PrimaryInkButton(
                    text = "Salvar perfil",
                    icon = Icons.Outlined.Save,
                    onClick = {
                        onSave(
                            UserEmailProfile(
                                employeeName = name,
                                employeeRole = role,
                                coordinatorEmail = coordinatorEmail,
                                recipientGreeting = greeting,
                                hrEmail = hrEmail,
                                employeeId = employeeId,
                                city = city,
                                unitDepartment = unitDept
                            )
                        )
                    }
                )
            }
        }
    }
}
