package br.com.pontosync.ui.letters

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.pontosync.domain.model.CreditCompensationMode
import br.com.pontosync.domain.model.DebitCompensationMode
import br.com.pontosync.domain.model.DebitShiftDirection
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.FixedScaleWeekdayResolver
import br.com.pontosync.domain.model.OfficialLetterType
import br.com.pontosync.domain.model.PartialDayDirection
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
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun LettersScreen(
    uiState: LettersUiState,
    onSelectType: (OfficialLetterType) -> Unit,
    onSelectCreditMode: (CreditCompensationMode) -> Unit,
    onSelectDebitMode: (DebitCompensationMode) -> Unit,
    onChangeCalendarMonth: (Long) -> Unit,
    onToggleCalendarDate: (String) -> Unit,
    onUpdatePeriodStart: (String) -> Unit,
    onUpdatePeriodEnd: (String) -> Unit,
    onUpdateManualTotal: (String, String) -> Unit,
    onUpdatePartialDaily: (String, String) -> Unit,
    onSelectPartialDirection: (PartialDayDirection) -> Unit,
    onUpdateDebitDaily: (String, String) -> Unit,
    onSelectDebitDirection: (DebitShiftDirection) -> Unit,
    onSetConfirmedNoMealBreak: (Boolean) -> Unit,
    onToggleIncidentSelected: (String) -> Unit,
    onUpdateNewIncidentDraft: (String, String, String) -> Unit,
    onAddManualIncident: () -> Unit,
    onUpdateFallbackCompensationPeriod: (String) -> Unit,
    onExportOfficialLetterPdf: ((ByteArray, String, CoordinatorSharePayload) -> Unit) -> Unit,
    onBuildEmailPayload: () -> CoordinatorSharePayload?,
    onNavigateToCentral: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var pendingSaveBytes by remember { mutableStateOf<ByteArray?>(null) }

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

    val palette = PontoSyncThemeDefaults.palette
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.surface,
        unfocusedContainerColor = palette.surface,
        focusedBorderColor = palette.actionPrimary,
        unfocusedBorderColor = palette.hairline
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Cartas oficiais",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Modelos 1, 2 e 3 prontos para assinatura e envio",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Saldo projetado",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    Text(
                        text = DurationFormatter.formatSignedMinutes(uiState.availableCreditMinutes),
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        fontWeight = FontWeight.SemiBold,
                        color = if (uiState.availableCreditMinutes >= 0) palette.credit else palette.debit
                    )
                }
            }
        }

        if (uiState.profile.employeeName.isBlank() || uiState.profile.unitDepartment.isBlank()) {
            item {
                EditorialSheet(containerColor = palette.surfaceSubtle.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Complete seu Nome, ID, Cidade e Unidade na Central para assinar as cartas automaticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onNavigateToCentral) {
                            Text("Perfil", style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
                        }
                    }
                }
            }
        }

        item {
            LetterTypeSelectorBar(
                selectedType = uiState.selectedType,
                onSelectType = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectType(it)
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

        when (uiState.selectedType) {
            OfficialLetterType.CREDIT_COMPENSATION -> {
                item {
                    CreditModelForm(
                        uiState = uiState,
                        fieldColors = fieldColors,
                        onSelectCreditMode = onSelectCreditMode,
                        onChangeCalendarMonth = onChangeCalendarMonth,
                        onToggleCalendarDate = onToggleCalendarDate,
                        onUpdatePeriodStart = onUpdatePeriodStart,
                        onUpdatePeriodEnd = onUpdatePeriodEnd,
                        onUpdateManualTotal = onUpdateManualTotal,
                        onUpdatePartialDaily = onUpdatePartialDaily,
                        onSelectPartialDirection = onSelectPartialDirection
                    )
                }
            }
            OfficialLetterType.DEBIT_COMPENSATION -> {
                item {
                    DebitModelForm(
                        uiState = uiState,
                        fieldColors = fieldColors,
                        onSelectDebitMode = onSelectDebitMode,
                        onChangeCalendarMonth = onChangeCalendarMonth,
                        onToggleCalendarDate = onToggleCalendarDate,
                        onUpdatePeriodStart = onUpdatePeriodStart,
                        onUpdatePeriodEnd = onUpdatePeriodEnd,
                        onUpdateManualTotal = onUpdateManualTotal,
                        onUpdateDebitDaily = onUpdateDebitDaily,
                        onSelectDebitDirection = onSelectDebitDirection,
                        onSetConfirmedNoMealBreak = onSetConfirmedNoMealBreak
                    )
                }
            }
            OfficialLetterType.DEBIT_ABSENCES_DELAYS -> {
                item {
                    AbsencesDelaysModelForm(
                        uiState = uiState,
                        fieldColors = fieldColors,
                        onToggleIncidentSelected = onToggleIncidentSelected,
                        onUpdateNewIncidentDraft = onUpdateNewIncidentDraft,
                        onAddManualIncident = onAddManualIncident,
                        onUpdateFallbackCompensationPeriod = onUpdateFallbackCompensationPeriod
                    )
                }
            }
        }

        uiState.previewLetter?.let { preview ->
            item {
                OfficialLetterPreviewCard(previewText = preview.bodyText, title = preview.type.fullTitle)
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PrimaryInkButton(
                    text = if (uiState.isExportingPdf) "Gerando PDF oficial..." else "Gerar e compartilhar PDF da carta",
                    icon = Icons.Outlined.Description,
                    enabled = !uiState.isExportingPdf,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExportOfficialLetterPdf { bytes, fileName, payload ->
                            CoordinatorIntentHelper.shareOfficialLetterPdf(
                                context = context,
                                pdfBytes = bytes,
                                fileName = fileName,
                                emailPayload = payload
                            )
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(
                        enabled = !uiState.isExportingPdf,
                        onClick = {
                            onExportOfficialLetterPdf { bytes, fileName, _ ->
                                pendingSaveBytes = bytes
                                savePdfLauncher.launch(fileName)
                            }
                        }
                    ) {
                        Text("Salvar PDF", style = MaterialTheme.typography.labelLarge, color = palette.inkSecondary)
                    }
                    TextButton(
                        onClick = {
                            onBuildEmailPayload()?.let { payload ->
                                CoordinatorIntentHelper.launchCoordinatorShare(context, payload)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MailOutline,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Enviar por e-mail",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(start = 5.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun LetterTypeSelectorBar(
    selectedType: OfficialLetterType,
    onSelectType: (OfficialLetterType) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceSubtle, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OfficialLetterType.entries.forEach { type ->
            val selected = selectedType == type
            Surface(
                onClick = { onSelectType(type) },
                color = if (selected) palette.actionPrimary else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = type.shortTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) palette.onActionPrimary else palette.inkSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditModelForm(
    uiState: LettersUiState,
    fieldColors: androidx.compose.material3.TextFieldColors,
    onSelectCreditMode: (CreditCompensationMode) -> Unit,
    onChangeCalendarMonth: (Long) -> Unit,
    onToggleCalendarDate: (String) -> Unit,
    onUpdatePeriodStart: (String) -> Unit,
    onUpdatePeriodEnd: (String) -> Unit,
    onUpdateManualTotal: (String, String) -> Unit,
    onUpdatePartialDaily: (String, String) -> Unit,
    onSelectPartialDirection: (PartialDayDirection) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorialSectionHeader(title = "Modelo 1 · Compensação a Crédito")
        EditorialSheet {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CreditCompensationMode.entries.forEach { mode ->
                        val selected = uiState.creditMode == mode
                        Surface(
                            onClick = { onSelectCreditMode(mode) },
                            color = if (selected) palette.actionPrimary else palette.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) palette.actionPrimary else palette.hairline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onActionPrimary else palette.inkSecondary
                                )
                            }
                        }
                    }
                }

                when (uiState.creditMode) {
                    CreditCompensationMode.SPECIFIC_DAYS -> {
                        CompactLetterCalendar(
                            displayedYearMonth = uiState.displayedYearMonth,
                            activeScaleCode = uiState.activeScaleCode,
                            selectedDates = uiState.selectedDates,
                            holidayDates = uiState.holidays.map { it.date }.toSet(),
                            scheduledDates = uiState.scheduledCompensations.map { it.targetDate }.toSet(),
                            onChangeMonth = onChangeCalendarMonth,
                            onToggleDate = onToggleCalendarDate
                        )
                        Text(
                            text = "Selecionado: ${uiState.selectedDates.size} dia(s) · Total ${DurationFormatter.formatUnsignedMinutes(uiState.selectedDaysTotalMinutes)}",
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                            color = palette.credit
                        )
                    }
                    CreditCompensationMode.DATE_PERIOD -> {
                        PeriodInputsBlock(
                            startIso = uiState.periodStartIso,
                            endIso = uiState.periodEndIso,
                            hours = uiState.manualTotalHours,
                            minutes = uiState.manualTotalMinutes,
                            fieldColors = fieldColors,
                            onUpdateStart = onUpdatePeriodStart,
                            onUpdateEnd = onUpdatePeriodEnd,
                            onUpdateTotal = onUpdateManualTotal
                        )
                    }
                    CreditCompensationMode.PARTIAL_DAY -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PartialDayDirection.entries.forEach { dir ->
                                val selected = uiState.partialDirection == dir
                                Surface(
                                    onClick = { onSelectPartialDirection(dir) },
                                    color = if (selected) palette.actionPrimary else palette.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (selected) palette.actionPrimary else palette.hairline),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = dir.chipLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) palette.onActionPrimary else palette.inkSecondary
                                        )
                                    }
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = uiState.partialDailyHours,
                                onValueChange = { onUpdatePartialDaily(it, uiState.partialDailyMinutes) },
                                label = { Text("Horas/dia") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = uiState.partialDailyMinutes,
                                onValueChange = { onUpdatePartialDaily(uiState.partialDailyHours, it) },
                                label = { Text("Min/dia") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        PeriodInputsBlock(
                            startIso = uiState.periodStartIso,
                            endIso = uiState.periodEndIso,
                            hours = uiState.manualTotalHours,
                            minutes = uiState.manualTotalMinutes,
                            fieldColors = fieldColors,
                            onUpdateStart = onUpdatePeriodStart,
                            onUpdateEnd = onUpdatePeriodEnd,
                            onUpdateTotal = onUpdateManualTotal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DebitModelForm(
    uiState: LettersUiState,
    fieldColors: androidx.compose.material3.TextFieldColors,
    onSelectDebitMode: (DebitCompensationMode) -> Unit,
    onChangeCalendarMonth: (Long) -> Unit,
    onToggleCalendarDate: (String) -> Unit,
    onUpdatePeriodStart: (String) -> Unit,
    onUpdatePeriodEnd: (String) -> Unit,
    onUpdateManualTotal: (String, String) -> Unit,
    onUpdateDebitDaily: (String, String) -> Unit,
    onSelectDebitDirection: (DebitShiftDirection) -> Unit,
    onSetConfirmedNoMealBreak: (Boolean) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorialSectionHeader(title = "Modelo 2 · Compensação a Débito")

        Surface(
            color = palette.debitWash,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.debit.copy(alpha = 0.3f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = palette.debit,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Regra obrigatória: o intervalo para descanso e refeição não deve, em hipótese alguma, ser utilizado para compensação de horas a débito.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.debit
                )
            }
        }

        EditorialSheet {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebitCompensationMode.entries.forEach { mode ->
                        val selected = uiState.debitMode == mode
                        Surface(
                            onClick = { onSelectDebitMode(mode) },
                            color = if (selected) palette.actionPrimary else palette.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) palette.actionPrimary else palette.hairline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onActionPrimary else palette.inkSecondary
                                )
                            }
                        }
                    }
                }

                if (uiState.debitMode == DebitCompensationMode.DATE_PERIOD) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DebitShiftDirection.entries.forEach { dir ->
                            val selected = uiState.debitDirection == dir
                            Surface(
                                onClick = { onSelectDebitDirection(dir) },
                                color = if (selected) palette.actionPrimary else palette.surface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) palette.actionPrimary else palette.hairline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = dir.chipLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) palette.onActionPrimary else palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.debitDailyHours,
                            onValueChange = { onUpdateDebitDaily(it, uiState.debitDailyMinutes) },
                            label = { Text("Horas/dia") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = uiState.debitDailyMinutes,
                            onValueChange = { onUpdateDebitDaily(uiState.debitDailyHours, it) },
                            label = { Text("Min/dia") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PeriodInputsBlock(
                        startIso = uiState.periodStartIso,
                        endIso = uiState.periodEndIso,
                        hours = uiState.manualTotalHours,
                        minutes = uiState.manualTotalMinutes,
                        fieldColors = fieldColors,
                        onUpdateStart = onUpdatePeriodStart,
                        onUpdateEnd = onUpdatePeriodEnd,
                        onUpdateTotal = onUpdateManualTotal
                    )
                } else {
                    CompactLetterCalendar(
                        displayedYearMonth = uiState.displayedYearMonth,
                        activeScaleCode = uiState.activeScaleCode,
                        selectedDates = uiState.selectedDates,
                        holidayDates = uiState.holidays.map { it.date }.toSet(),
                        scheduledDates = uiState.scheduledCompensations.map { it.targetDate }.toSet(),
                        onChangeMonth = onChangeCalendarMonth,
                        onToggleDate = onToggleCalendarDate
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSetConfirmedNoMealBreak(!uiState.confirmedNoMealBreak) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = uiState.confirmedNoMealBreak,
                        onCheckedChange = onSetConfirmedNoMealBreak,
                        colors = CheckboxDefaults.colors(checkedColor = palette.actionPrimary)
                    )
                    Text(
                        text = "Confirmo que não utilizarei o intervalo de descanso e refeição.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AbsencesDelaysModelForm(
    uiState: LettersUiState,
    fieldColors: androidx.compose.material3.TextFieldColors,
    onToggleIncidentSelected: (String) -> Unit,
    onUpdateNewIncidentDraft: (String, String, String) -> Unit,
    onAddManualIncident: () -> Unit,
    onUpdateFallbackCompensationPeriod: (String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val requiresPlan = uiState.previewLetter?.requiresCompensationPeriodInModel3 == true

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorialSectionHeader(title = "Modelo 3 · Faltas e Atrasos (> 15 min)")
        EditorialSheet {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.incidents.isEmpty()) {
                    Text(
                        text = "Nenhuma falta ou atraso > 15 min detectado automaticamente. Adicione abaixo ou importe a Justificativa do RH.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                } else {
                    uiState.incidents.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleIncidentSelected(item.isoDate) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { onToggleIncidentSelected(item.isoDate) },
                                colors = CheckboxDefaults.colors(checkedColor = palette.actionPrimary)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${HumanDateFormatter.formatBrDate(item.isoDate)} · ${item.kindLabel}",
                                    style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = item.formattedDuration,
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = palette.debit
                                )
                            }
                        }
                    }
                }

                EditorialHairline()

                Text(
                    text = "Adicionar falta ou atraso (> 15 min)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.newIncidentDateIso,
                        onValueChange = { onUpdateNewIncidentDraft(it, uiState.newIncidentMinutes, uiState.newIncidentKind) },
                        label = { Text("Data (AAAA-MM-DD)") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = uiState.newIncidentMinutes,
                        onValueChange = { onUpdateNewIncidentDraft(uiState.newIncidentDateIso, it, uiState.newIncidentKind) },
                        label = { Text("Minutos") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("falta", "atraso").forEach { kind ->
                            val selected = uiState.newIncidentKind == kind
                            Surface(
                                onClick = { onUpdateNewIncidentDraft(uiState.newIncidentDateIso, uiState.newIncidentMinutes, kind) },
                                color = if (selected) palette.actionPrimary else palette.surface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) palette.actionPrimary else palette.hairline)
                            ) {
                                Text(
                                    text = kind.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onActionPrimary else palette.inkSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    TextButton(onClick = onAddManualIncident) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Adicionar", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (requiresPlan) {
                    EditorialHairline()
                    Surface(
                        color = palette.debitWash,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.debit.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = "Saldo a crédito insuficiente para cobrir o débito. Informe o período de compensação na própria carta:",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.debit,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = uiState.fallbackCompensationPeriod,
                        onValueChange = onUpdateFallbackCompensationPeriod,
                        label = { Text("Período de compensação") },
                        placeholder = { Text("Ex.: de 15/12/2026 até 22/12/2026") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodInputsBlock(
    startIso: String,
    endIso: String,
    hours: String,
    minutes: String,
    fieldColors: androidx.compose.material3.TextFieldColors,
    onUpdateStart: (String) -> Unit,
    onUpdateEnd: (String) -> Unit,
    onUpdateTotal: (String, String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = startIso,
            onValueChange = onUpdateStart,
            label = { Text("Início (AAAA-MM-DD)") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = endIso,
            onValueChange = onUpdateEnd,
            label = { Text("Fim (AAAA-MM-DD)") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = hours,
            onValueChange = { onUpdateTotal(it, minutes) },
            label = { Text("Total horas") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = minutes,
            onValueChange = { onUpdateTotal(hours, it) },
            label = { Text("Total min") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CompactLetterCalendar(
    displayedYearMonth: String,
    activeScaleCode: String,
    selectedDates: Set<String>,
    holidayDates: Set<String>,
    scheduledDates: Set<String>,
    onChangeMonth: (Long) -> Unit,
    onToggleDate: (String) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    val ym = remember(displayedYearMonth) {
        runCatching { YearMonth.parse(displayedYearMonth) }.getOrDefault(YearMonth.now())
    }
    val firstDayOfMonth = ym.atDay(1)
    val startOffset = firstDayOfMonth.dayOfWeek.value % 7 // Dom = 0
    val daysInMonth = ym.lengthOfMonth()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = HumanDateFormatter.formatYearMonth(displayedYearMonth),
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            Row {
                IconButton(onClick = { onChangeMonth(-1) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Mês anterior")
                }
                IconButton(onClick = { onChangeMonth(1) }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Próximo mês")
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val totalCells = startOffset + daysInMonth
        val rows = (totalCells + 6) / 7
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (col in 0 until 7) {
                    val dayNum = row * 7 + col - startOffset + 1
                    if (dayNum !in 1..daysInMonth) {
                        Spacer(modifier = Modifier.weight(1f).height(40.dp))
                    } else {
                        val date = ym.atDay(dayNum)
                        val iso = date.toString()
                        val shift = FixedScaleWeekdayResolver.resolveForDate(iso, activeScaleCode)
                        val isHoliday = iso in holidayDates
                        val isSelected = iso in selectedDates
                        val isScheduled = iso in scheduledDates
                        val enabled = shift.isWorkDay && !isHoliday

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .background(
                                    color = when {
                                        isSelected -> palette.actionPrimary
                                        isScheduled -> palette.scheduledWash
                                        isHoliday -> palette.holidayWash
                                        else -> Color.Transparent
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable(enabled = enabled) { onToggleDate(iso) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                    color = when {
                                        isSelected -> palette.onActionPrimary
                                        isHoliday -> palette.holiday
                                        !enabled -> palette.inkMuted.copy(alpha = 0.45f)
                                        else -> palette.inkPrimary
                                    }
                                )
                                if (shift.isWorkDay && !isHoliday) {
                                    Text(
                                        text = shift.formattedWorkload,
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = if (isSelected) palette.onActionPrimary.copy(alpha = 0.8f) else palette.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficialLetterPreviewCard(
    previewText: String,
    title: String
) {
    val palette = PontoSyncThemeDefaults.palette
    var expanded by remember { mutableStateOf(false) }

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
                    text = "Prévia da carta oficial",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = palette.inkMuted
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(ImpeccableMotion.STANDARD_MS, easing = ImpeccableMotion.StandardEasing)) +
                fadeIn(tween(ImpeccableMotion.FAST_MS)),
            exit = shrinkVertically(tween(ImpeccableMotion.FAST_MS, easing = ImpeccableMotion.StandardEasing)) +
                fadeOut(tween(ImpeccableMotion.FAST_MS))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceSubtle.copy(alpha = 0.45f))
                    .padding(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(140.dp)
                        .background(palette.actionPrimary, CircleShape)
                )
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkPrimary,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
}
