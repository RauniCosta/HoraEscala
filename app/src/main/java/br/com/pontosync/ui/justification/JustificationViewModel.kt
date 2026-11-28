package br.com.pontosync.ui.justification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.pontosync.data.local.InMemoryUserProfileRepository
import br.com.pontosync.data.pdf.JustificationPdfService
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationRow
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.JustificationValidationSummary
import br.com.pontosync.domain.model.UserEmailProfile
import br.com.pontosync.domain.parser.JustificationReportTextParser
import br.com.pontosync.domain.repository.UserProfileRepository
import br.com.pontosync.domain.usecase.CoordinatorSharePayload
import br.com.pontosync.domain.usecase.GenerateJustificationEmailUseCase
import br.com.pontosync.domain.usecase.JustificationRulesEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class JustificationUiState(
    val document: JustificationDocument? = null,
    val hasOriginalPdf: Boolean = false,
    val fillDateIso: String = LocalDate.now().toString(),
    val expandedRowDate: String? = null,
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
        isReadyToExport = false
    )
) {
    val fillDate: LocalDate
        get() = runCatching { LocalDate.parse(fillDateIso) }.getOrElse { LocalDate.now() }

    val requiredRows: List<JustificationRow>
        get() = document?.rows?.filter {
            JustificationRulesEngine.requiresJustification(it, fillDate)
        }.orEmpty()

    val ignoredFutureAbsences: List<JustificationRow>
        get() = document?.rows?.filter {
            JustificationRulesEngine.isFutureAbsence(it, fillDate)
        }.orEmpty()
}

class JustificationViewModel(
    private val pdfService: JustificationPdfService,
    private val parser: JustificationReportTextParser = JustificationReportTextParser(),
    private val userProfileRepository: UserProfileRepository = InMemoryUserProfileRepository(),
    private val generateJustificationEmailUseCase: GenerateJustificationEmailUseCase = GenerateJustificationEmailUseCase(),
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
                            val enrichedDoc = prePopulateImparSlots(parsedDoc)
                            val validation = JustificationRulesEngine.validateDocument(enrichedDoc, fillDate)
                            val firstRequired = enrichedDoc.rows.firstOrNull {
                                JustificationRulesEngine.requiresJustification(it, fillDate)
                            }?.isoDate

                            _uiState.update { state ->
                                state.copy(
                                    document = enrichedDoc,
                                    hasOriginalPdf = true,
                                    expandedRowDate = firstRequired,
                                    senderName = state.senderName.ifBlank { parsedDoc.employeeName },
                                    senderRole = state.senderRole.ifBlank { parsedDoc.role },
                                    isLoading = false,
                                    validation = validation,
                                    statusMessage = buildImportSummary(validation),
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
        _uiState.update { state ->
            val nextDate = state.fillDate.plusDays(offsetDays)
            val doc = state.document
            val validation = if (doc != null) {
                JustificationRulesEngine.validateDocument(doc, nextDate)
            } else {
                state.validation
            }
            state.copy(
                fillDateIso = nextDate.toString(),
                validation = validation,
                statusMessage = null,
                isError = false
            )
        }
    }

    fun setFillDate(date: LocalDate) {
        _uiState.update { state ->
            val doc = state.document
            val validation = if (doc != null) {
                JustificationRulesEngine.validateDocument(doc, date)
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
            pdfService.generateFilledPdf(sourceBytes, doc, state.fillDate).fold(
                onSuccess = { filledBytes ->
                    val payload = generateJustificationEmailUseCase(
                        employeeName = state.senderName.ifBlank { doc.employeeName },
                        employeeRole = state.senderRole.ifBlank { doc.role },
                        periodLabel = doc.periodLabel,
                        justifiedCount = state.validation.completedCount,
                        recipientEmail = state.recipientEmail
                    )
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            statusMessage = "PDF preenchido gerado (${state.validation.completedCount}/${state.validation.requiredCount}).",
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
        _uiState.update { state ->
            val doc = state.document ?: return@update state
            val updatedRows = doc.rows.map { row ->
                if (row.isoDate == isoDate) transform(row) else row
            }
            val updatedDoc = doc.copy(rows = updatedRows)
            val validation = JustificationRulesEngine.validateDocument(updatedDoc, state.fillDate)
            state.copy(
                document = updatedDoc,
                validation = validation,
                statusMessage = null,
                isError = false
            )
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

    private fun formatTimeInput(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(4)
        return when {
            digits.length <= 2 -> digits
            else -> "${digits.substring(0, 2)}:${digits.substring(2)}"
        }
    }

    private fun buildImportSummary(validation: JustificationValidationSummary): String {
        val ignored = if (validation.ignoredFutureAbsencesCount > 0) {
            " (${validation.ignoredFutureAbsencesCount} falta(s) futura(s) ignorada(s))."
        } else {
            "."
        }
        return "${validation.requiredCount} item(ns) para justificar$ignored"
    }
}
