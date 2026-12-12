package br.com.pontosync.ui.justification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.pontosync.data.local.InMemoryJustificationHistoryRepository
import br.com.pontosync.data.local.InMemoryPunchReminderConfigRepository
import br.com.pontosync.data.local.InMemoryUserProfileRepository
import br.com.pontosync.data.pdf.JustificationPdfService
import br.com.pontosync.data.repository.InMemoryPreJustificationRepository
import br.com.pontosync.data.repository.InMemoryPunchReceiptRepository
import br.com.pontosync.domain.model.DebitIncidentItem
import br.com.pontosync.domain.model.DetectedMonthDeviation
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationFortnight
import br.com.pontosync.domain.model.JustificationRow
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.JustificationValidationSummary
import br.com.pontosync.domain.model.PreJustificationDraft
import br.com.pontosync.domain.parser.JustificationReportTextParser
import br.com.pontosync.domain.repository.JustificationHistoryRepository
import br.com.pontosync.domain.repository.PreJustificationRepository
import br.com.pontosync.domain.repository.PunchReceiptRepository
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import br.com.pontosync.domain.repository.UserProfileRepository
import br.com.pontosync.domain.usecase.BuildPreJustificationsAndForecastUseCase
import br.com.pontosync.domain.usecase.CoordinatorSharePayload
import br.com.pontosync.domain.usecase.GenerateJustificationEmailUseCase
import br.com.pontosync.domain.usecase.JustificationRulesEngine
import br.com.pontosync.ui.components.HumanDateFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class JustificationUiState(
    val document: JustificationDocument? = null,
    val hasOriginalPdf: Boolean = false,
    val fillDateIso: String = LocalDate.now().toString(),
    val selectedFortnight: JustificationFortnight = JustificationFortnight.FIRST,
    val firstFortnightCutoffIso: String? = null,
    val expandedRowDate: String? = null,
    val preparedDeviations: List<DetectedMonthDeviation> = emptyList(),
    val preFilledFromDraftsCount: Int = 0,
    val debitIncidentsForLetter: List<DebitIncidentItem> = emptyList(),
    val senderName: String = "",
    val senderRole: String = "",
    val recipientEmail: String = "",
    val isLoading: Boolean = false,
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val validation: JustificationValidationSummary = JustificationValidationSummary(
        requiredCount = 0,
        completedCount = 0,
        pendingCount = 0,
        ignoredFutureAbsencesCount = 0,
        isReadyToExport = false,
        skippedFirstFortnightCount = 0
    )
) {
    val fillDate: LocalDate
        get() = runCatching { LocalDate.parse(fillDateIso) }.getOrElse { LocalDate.now() }

    val firstFortnightCutoff: LocalDate?
        get() = firstFortnightCutoffIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    val requiredRows: List<JustificationRow>
        get() = document?.rows?.filter {
            JustificationRulesEngine.requiresJustification(
                row = it,
                fillDate = fillDate,
                fortnight = selectedFortnight,
                firstFortnightCutoff = firstFortnightCutoff
            )
        }.orEmpty()

    val ignoredFutureAbsences: List<JustificationRow>
        get() = document?.rows?.filter {
            JustificationRulesEngine.isFutureAbsence(
                row = it,
                fillDate = fillDate,
                fortnight = selectedFortnight,
                firstFortnightCutoff = firstFortnightCutoff
            )
        }.orEmpty()

    val skippedFirstFortnightRows: List<JustificationRow>
        get() = document?.rows?.filter {
            JustificationRulesEngine.isCoveredByFirstFortnight(
                row = it,
                fortnight = selectedFortnight,
                firstFortnightCutoff = firstFortnightCutoff
            )
        }.orEmpty()
}

class JustificationViewModel(
    private val pdfService: JustificationPdfService,
    private val parser: JustificationReportTextParser = JustificationReportTextParser(),
    private val userProfileRepository: UserProfileRepository = InMemoryUserProfileRepository(),
    private val generateJustificationEmailUseCase: GenerateJustificationEmailUseCase = GenerateJustificationEmailUseCase(),
    private val historyRepository: JustificationHistoryRepository = InMemoryJustificationHistoryRepository(),
    private val preJustificationRepository: PreJustificationRepository = InMemoryPreJustificationRepository(),
    private val punchReceiptRepository: PunchReceiptRepository = InMemoryPunchReceiptRepository(),
    private val reminderConfigRepository: PunchReminderConfigRepository = InMemoryPunchReminderConfigRepository(),
    private val buildForecastUseCase: BuildPreJustificationsAndForecastUseCase = BuildPreJustificationsAndForecastUseCase(),
    initialFillDate: LocalDate = LocalDate.now()
) : ViewModel() {

    private var originalPdfBytes: ByteArray? = null

    private val _uiState = MutableStateFlow(
        JustificationUiState(fillDateIso = initialFillDate.toString())
    )
    val uiState: StateFlow<JustificationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userProfileRepository.observeProfile().collect { profile ->
                _uiState.update { state ->
                    state.copy(
                        senderName = state.senderName.ifBlank { profile.employeeName },
                        senderRole = state.senderRole.ifBlank { profile.employeeRole },
                        recipientEmail = state.recipientEmail.ifBlank {
                            profile.hrEmail.ifBlank { profile.coordinatorEmail }
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(
                punchReceiptRepository.observeReceipts(),
                preJustificationRepository.observeDrafts(),
                reminderConfigRepository.observeConfig()
            ) { receipts, drafts, config ->
                val fillDate = _uiState.value.fillDate
                val targetYm = receipts.maxByOrNull { it.isoDate }
                    ?.referenceYearMonth
                    ?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                    ?: YearMonth.from(fillDate)
                val deviations = buildForecastUseCase.detectMonthDeviations(
                    yearMonth = targetYm,
                    today = fillDate,
                    receipts = receipts,
                    draftsByIsoDate = drafts.associateBy { it.isoDate },
                    scaleCode = config.scaleCode
                )
                deviations
            }.collect { deviations ->
                _uiState.update { state ->
                    val incidents = buildForecastUseCase.extractDebitIncidentsForModel3(
                        document = state.document,
                        fillDate = state.fillDate,
                        deviations = deviations
                    )
                    state.copy(
                        preparedDeviations = deviations,
                        debitIncidentsForLetter = incidents
                    )
                }
            }
        }
    }

    fun savePreJustificationDraft(
        isoDate: String,
        expectedType: JustificationType,
        reason: String,
        missingPunchTime: String = "",
        balanceReason: String = ""
    ) {
        viewModelScope.launch {
            val missingMap = if (expectedType == JustificationType.IMPAR && missingPunchTime.isNotBlank()) {
                mapOf(1 to formatTimeInput(missingPunchTime))
            } else {
                emptyMap()
            }
            preJustificationRepository.saveDraft(
                PreJustificationDraft(
                    isoDate = isoDate,
                    expectedType = expectedType,
                    reason = reason.trim(),
                    missingPunches = missingMap,
                    balanceReason = balanceReason.trim(),
                    updatedAtEpochMillis = System.currentTimeMillis()
                )
            )
            _uiState.update {
                it.copy(
                    statusMessage = "Pré-justificativa salva para $isoDate.",
                    isError = false
                )
            }
        }
    }

    fun importJustificationPdf(pdfBytes: ByteArray) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, statusMessage = "Lendo documento do RH...", isError = false)
            }
            pdfService.extractPagesText(pdfBytes).fold(
                onSuccess = { pageTexts ->
                    parser.parse(pageTexts).fold(
                        onSuccess = { parsedDoc ->
                            originalPdfBytes = pdfBytes
                            val fillDate = _uiState.value.fillDate
                            val slottedDoc = prePopulateImparSlots(parsedDoc)
                            val savedDrafts = preJustificationRepository.getAllDrafts().associateBy { it.isoDate }
                            val (enrichedDoc, preFilledCount) = buildForecastUseCase.applyDraftsToJustificationDocument(
                                document = slottedDoc,
                                draftsByIsoDate = savedDrafts
                            )
                            val savedCutoff = historyRepository.getFirstFortnightCutoff(enrichedDoc.periodKey)
                            val activeFortnight = if (savedCutoff != null) {
                                JustificationFortnight.SECOND
                            } else {
                                JustificationFortnight.FIRST
                            }
                            val validation = JustificationRulesEngine.validateDocument(
                                document = enrichedDoc,
                                fillDate = fillDate,
                                fortnight = activeFortnight,
                                firstFortnightCutoff = savedCutoff
                            )
                            val firstRequired = enrichedDoc.rows.firstOrNull {
                                JustificationRulesEngine.requiresJustification(
                                    row = it,
                                    fillDate = fillDate,
                                    fortnight = activeFortnight,
                                    firstFortnightCutoff = savedCutoff
                                )
                            }?.isoDate
                            val incidents = buildForecastUseCase.extractDebitIncidentsForModel3(
                                document = enrichedDoc,
                                fillDate = fillDate,
                                deviations = _uiState.value.preparedDeviations
                            )

                            _uiState.update { state ->
                                state.copy(
                                    document = enrichedDoc,
                                    hasOriginalPdf = true,
                                    selectedFortnight = activeFortnight,
                                    firstFortnightCutoffIso = savedCutoff?.toString(),
                                    expandedRowDate = firstRequired,
                                    preFilledFromDraftsCount = preFilledCount,
                                    debitIncidentsForLetter = incidents,
                                    senderName = state.senderName.ifBlank { parsedDoc.employeeName },
                                    senderRole = state.senderRole.ifBlank { parsedDoc.role },
                                    isLoading = false,
                                    validation = validation,
                                    statusMessage = buildImportSummary(validation, activeFortnight, savedCutoff, preFilledCount),
                                    isError = false
                                )
                            }
                        },
                        onFailure = { err ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    statusMessage = err.message ?: "Não foi possível interpretar o PDF.",
                                    isError = true
                                )
                            }
                        }
                    )
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "Erro ao abrir PDF: ${err.message}",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    fun selectFortnight(fortnight: JustificationFortnight) {
        val currentState = _uiState.value
        val doc = currentState.document
        var cutoff = currentState.firstFortnightCutoff
        if (fortnight == JustificationFortnight.SECOND && cutoff == null && doc != null) {
            cutoff = doc.defaultFirstFortnightCutoff()
            if (cutoff != null) {
                viewModelScope.launch {
                    historyRepository.saveFirstFortnightCutoff(doc.periodKey, cutoff)
                }
            }
        }
        _uiState.update { state ->
            val currentDoc = state.document
            val validation = if (currentDoc != null) {
                JustificationRulesEngine.validateDocument(
                    document = currentDoc,
                    fillDate = state.fillDate,
                    fortnight = fortnight,
                    firstFortnightCutoff = cutoff
                )
            } else {
                state.validation
            }
            val firstRequired = currentDoc?.rows?.firstOrNull {
                JustificationRulesEngine.requiresJustification(
                    row = it,
                    fillDate = state.fillDate,
                    fortnight = fortnight,
                    firstFortnightCutoff = cutoff
                )
            }?.isoDate
            state.copy(
                selectedFortnight = fortnight,
                firstFortnightCutoffIso = cutoff?.toString(),
                expandedRowDate = firstRequired,
                validation = validation,
                statusMessage = null,
                isError = false
            )
        }
    }

    fun changeFirstFortnightCutoff(offsetDays: Long) {
        val state = _uiState.value
        val doc = state.document ?: return
        val baseDate = state.firstFortnightCutoff ?: doc.defaultFirstFortnightCutoff() ?: state.fillDate
        val shifted = clampToPeriod(doc, baseDate.plusDays(offsetDays))
        setFirstFortnightCutoff(shifted)
    }

    fun setFirstFortnightCutoff(cutoffDate: LocalDate) {
        val doc = _uiState.value.document ?: return
        val clamped = clampToPeriod(doc, cutoffDate)
        viewModelScope.launch {
            historyRepository.saveFirstFortnightCutoff(doc.periodKey, clamped)
        }
        _uiState.update { state ->
            val currentDoc = state.document ?: return@update state
            val validation = JustificationRulesEngine.validateDocument(
                document = currentDoc,
                fillDate = state.fillDate,
                fortnight = state.selectedFortnight,
                firstFortnightCutoff = clamped
            )
            val currentExpandedStillRequired = state.expandedRowDate != null && currentDoc.rows.any {
                it.isoDate == state.expandedRowDate && JustificationRulesEngine.requiresJustification(
                    row = it,
                    fillDate = state.fillDate,
                    fortnight = state.selectedFortnight,
                    firstFortnightCutoff = clamped
                )
            }
            val nextExpanded = if (currentExpandedStillRequired) {
                state.expandedRowDate
            } else {
                currentDoc.rows.firstOrNull {
                    JustificationRulesEngine.requiresJustification(
                        row = it,
                        fillDate = state.fillDate,
                        fortnight = state.selectedFortnight,
                        firstFortnightCutoff = clamped
                    )
                }?.isoDate
            }
            state.copy(
                firstFortnightCutoffIso = clamped.toString(),
                expandedRowDate = nextExpanded,
                validation = validation,
                statusMessage = null,
                isError = false
            )
        }
    }

    fun saveCurrentFirstFortnightCutoff() {
        val state = _uiState.value
        val doc = state.document ?: return
        val cutoff = JustificationRulesEngine.resolveFirstFortnightCutoffDate(doc, state.fillDate)
        viewModelScope.launch {
            historyRepository.saveFirstFortnightCutoff(doc.periodKey, cutoff)
        }
        _uiState.update { current ->
            val currentDoc = current.document ?: return@update current
            val validation = JustificationRulesEngine.validateDocument(
                document = currentDoc,
                fillDate = current.fillDate,
                fortnight = current.selectedFortnight,
                firstFortnightCutoff = cutoff
            )
            current.copy(
                firstFortnightCutoffIso = cutoff.toString(),
                validation = validation,
                statusMessage = "1ª quinzena salva até ${HumanDateFormatter.formatBrDate(cutoff.toString())}.",
                isError = false
            )
        }
    }

    fun clearFirstFortnightCutoff() {
        val doc = _uiState.value.document ?: return
        viewModelScope.launch {
            historyRepository.clearFirstFortnightCutoff(doc.periodKey)
        }
        _uiState.update { state ->
            val currentDoc = state.document ?: return@update state
            val validation = JustificationRulesEngine.validateDocument(
                document = currentDoc,
                fillDate = state.fillDate,
                fortnight = state.selectedFortnight,
                firstFortnightCutoff = null
            )
            state.copy(
                firstFortnightCutoffIso = null,
                validation = validation,
                statusMessage = "Corte da 1ª quinzena removido.",
                isError = false
            )
        }
    }

    fun updateSenderName(value: String) {
        _uiState.update { it.copy(senderName = value, statusMessage = null, isError = false) }
        persistSenderProfile()
    }

    fun updateRecipientEmail(value: String) {
        _uiState.update { it.copy(recipientEmail = value, statusMessage = null, isError = false) }
        persistSenderProfile()
    }

    private fun persistSenderProfile() {
        val state = _uiState.value
        viewModelScope.launch {
            val current = userProfileRepository.observeProfile().first()
            userProfileRepository.saveProfile(
                current.copy(
                    employeeName = state.senderName.trim(),
                    hrEmail = state.recipientEmail.trim()
                )
            )
        }
    }

    fun changeFillDate(offsetDays: Long) {
        setFillDate(_uiState.value.fillDate.plusDays(offsetDays))
    }

    fun setFillDate(date: LocalDate) {
        _uiState.update { state ->
            val doc = state.document
            val validation = if (doc != null) {
                JustificationRulesEngine.validateDocument(
                    document = doc,
                    fillDate = date,
                    fortnight = state.selectedFortnight,
                    firstFortnightCutoff = state.firstFortnightCutoff
                )
            } else {
                state.validation
            }
            state.copy(
                fillDateIso = date.toString(),
                validation = validation,
                statusMessage = null,
                isError = false
            )
        }
    }

    fun toggleExpandRow(isoDate: String) {
        _uiState.update { state ->
            val next = if (state.expandedRowDate == isoDate) null else isoDate
            state.copy(expandedRowDate = next)
        }
    }

    fun updateRowReason(isoDate: String, reason: String) {
        mutateRow(isoDate) { row -> row.copy(reason = reason) }
    }

    fun updateRowBalanceReason(isoDate: String, balanceReason: String) {
        mutateRow(isoDate) { row -> row.copy(balanceReason = balanceReason) }
    }

    fun updateMissingPunch(isoDate: String, slotIndex: Int, rawValue: String) {
        val formatted = formatTimeInput(rawValue)
        mutateRow(isoDate) { row ->
            val updatedMap = row.missingPunches.toMutableMap()
            updatedMap[slotIndex.coerceIn(1, 8)] = formatted
            row.copy(missingPunches = updatedMap)
        }
    }

    fun toggleMissingPunchSlot(isoDate: String, slotIndex: Int) {
        val clamped = slotIndex.coerceIn(1, 8)
        mutateRow(isoDate) { row ->
            val updatedMap = row.missingPunches.toMutableMap()
            if (updatedMap.containsKey(clamped)) {
                updatedMap.remove(clamped)
            } else {
                updatedMap[clamped] = ""
            }
            row.copy(missingPunches = updatedMap)
        }
    }

    fun exportFilledPdf(
        onPdfReady: (pdfBytes: ByteArray, fileName: String, emailPayload: CoordinatorSharePayload) -> Unit
    ) {
        val state = _uiState.value
        val doc = state.document
        val sourceBytes = originalPdfBytes
        if (doc == null || sourceBytes == null) {
            _uiState.update {
                it.copy(statusMessage = "Selecione primeiro o PDF de justificativa do RH.", isError = true)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, statusMessage = null, isError = false) }
            pdfService.generateFilledPdf(
                originalPdfBytes = sourceBytes,
                document = doc,
                fillDate = state.fillDate,
                fortnight = state.selectedFortnight,
                firstFortnightCutoff = state.firstFortnightCutoff
            ).fold(
                onSuccess = { filledBytes ->
                    var savedCutoff: LocalDate? = state.firstFortnightCutoff
                    if (state.selectedFortnight == JustificationFortnight.FIRST) {
                        val resolvedCutoff = JustificationRulesEngine.resolveFirstFortnightCutoffDate(doc, state.fillDate)
                        historyRepository.saveFirstFortnightCutoff(doc.periodKey, resolvedCutoff)
                        savedCutoff = resolvedCutoff
                    }

                    val periodWithFortnight = if (doc.periodLabel.isNotBlank()) {
                        "${doc.periodLabel} (${state.selectedFortnight.label})"
                    } else {
                        state.selectedFortnight.label
                    }
                    val payload = generateJustificationEmailUseCase(
                        employeeName = state.senderName.ifBlank { doc.employeeName },
                        employeeRole = state.senderRole.ifBlank { doc.role },
                        periodLabel = periodWithFortnight,
                        justifiedCount = state.validation.completedCount,
                        recipientEmail = state.recipientEmail
                    )
                    val cutoffNotice = if (state.selectedFortnight == JustificationFortnight.FIRST && savedCutoff != null) {
                        " Corte da 1ª quinzena salvo até ${HumanDateFormatter.formatBrDate(savedCutoff.toString())}."
                    } else {
                        ""
                    }
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            firstFortnightCutoffIso = savedCutoff?.toString(),
                            statusMessage = "PDF da ${state.selectedFortnight.label} gerado (${state.validation.completedCount}/${state.validation.requiredCount}).$cutoffNotice",
                            isError = false
                        )
                    }
                    onPdfReady(filledBytes, doc.suggestedFileName(), payload)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            statusMessage = "Falha ao gerar PDF preenchido: ${err.message}",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    private fun mutateRow(isoDate: String, transform: (JustificationRow) -> JustificationRow) {
        var persistedRow: JustificationRow? = null
        _uiState.update { state ->
            val doc = state.document ?: return@update state
            val updatedRows = doc.rows.map { row ->
                if (row.isoDate == isoDate) {
                    val next = transform(row)
                    persistedRow = next
                    next
                } else {
                    row
                }
            }
            val updatedDoc = doc.copy(rows = updatedRows)
            val validation = JustificationRulesEngine.validateDocument(
                document = updatedDoc,
                fillDate = state.fillDate,
                fortnight = state.selectedFortnight,
                firstFortnightCutoff = state.firstFortnightCutoff
            )
            state.copy(
                document = updatedDoc,
                validation = validation,
                statusMessage = null,
                isError = false
            )
        }
        persistedRow?.let { row ->
            viewModelScope.launch {
                preJustificationRepository.saveDraft(
                    PreJustificationDraft(
                        isoDate = row.isoDate,
                        expectedType = row.type,
                        reason = row.reason,
                        missingPunches = row.missingPunches.filterValues { it.isNotBlank() },
                        balanceReason = row.balanceReason,
                        updatedAtEpochMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private fun prePopulateImparSlots(doc: JustificationDocument): JustificationDocument {
        val updatedRows = doc.rows.map { row ->
            if (row.type == JustificationType.IMPAR && row.missingPunches.isEmpty()) {
                val suggestedSlots = JustificationRulesEngine.suggestMissingSlots(row, doc)
                row.copy(missingPunches = suggestedSlots.associateWith { "" })
            } else {
                row
            }
        }
        return doc.copy(rows = updatedRows)
    }

    private fun clampToPeriod(doc: JustificationDocument, date: LocalDate): LocalDate {
        val start = doc.periodStartDate
        val end = doc.periodEndDate
        return when {
            start != null && date.isBefore(start) -> start
            end != null && date.isAfter(end) -> end
            else -> date
        }
    }

    private fun formatTimeInput(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(4)
        return when {
            digits.length <= 2 -> digits
            else -> "${digits.substring(0, 2)}:${digits.substring(2)}"
        }
    }

    private fun buildImportSummary(
        validation: JustificationValidationSummary,
        fortnight: JustificationFortnight,
        savedCutoff: LocalDate?,
        preFilledCount: Int = 0
    ): String {
        val details = buildList {
            if (preFilledCount > 0) {
                add("$preFilledCount pré-preenchido(s) das marcações")
            }
            if (fortnight == JustificationFortnight.SECOND && savedCutoff != null) {
                add("2ª quinzena após ${HumanDateFormatter.formatBrDate(savedCutoff.toString())}")
            }
            if (validation.skippedFirstFortnightCount > 0) {
                add("${validation.skippedFirstFortnightCount} da 1ª quinzena já justificado(s)")
            }
            if (validation.ignoredFutureAbsencesCount > 0) {
                add("${validation.ignoredFutureAbsencesCount} falta(s) futura(s) ignorada(s)")
            }
        }
        val suffix = if (details.isNotEmpty()) " (${details.joinToString(" · ")})." else "."
        return "${validation.requiredCount} item(ns) para justificar$suffix"
    }
}
