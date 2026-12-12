package br.com.pontosync.ui.central

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.pontosync.data.local.InMemoryPunchReminderConfigRepository
import br.com.pontosync.data.local.InMemoryUserProfileRepository
import br.com.pontosync.data.pdf.PdfDocumentTypeDetector
import br.com.pontosync.data.pdf.PdfTextExtractor
import br.com.pontosync.data.reminder.NoOpPunchReminderController
import br.com.pontosync.domain.model.DetectedPdfDocumentType
import br.com.pontosync.domain.model.NextPunchReminder
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.UserEmailProfile
import br.com.pontosync.domain.parser.EspelhoPontoTextParser
import br.com.pontosync.domain.parser.SampleEspelhoFixtures
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.PunchReceiptRepository
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import br.com.pontosync.domain.repository.PunchReminderController
import br.com.pontosync.domain.repository.TimeCardRepository
import br.com.pontosync.domain.repository.UserProfileRepository
import br.com.pontosync.domain.usecase.ComputeNextPunchReminderUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class CentralHubUiState(
    val importedSheets: List<TimeCardSheet> = emptyList(),
    val expandedSheetMonth: String? = null,
    val receiptsCount: Int = 0,
    val holidaysCount: Int = 0,
    val reminderConfig: PunchReminderConfig = PunchReminderConfig(),
    val nextReminder: NextPunchReminder? = null,
    val profile: UserEmailProfile = UserEmailProfile(),
    val isImporting: Boolean = false,
    val isSyncingHolidays: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

class CentralHubViewModel(
    private val timeCardRepository: TimeCardRepository,
    private val punchReceiptRepository: PunchReceiptRepository,
    private val holidayRepository: HolidayRepository,
    private val reminderConfigRepository: PunchReminderConfigRepository = InMemoryPunchReminderConfigRepository(),
    private val reminderController: PunchReminderController = NoOpPunchReminderController(),
    private val userProfileRepository: UserProfileRepository = InMemoryUserProfileRepository(),
    private val pdfTextExtractor: PdfTextExtractor,
    private val computeNextReminderUseCase: ComputeNextPunchReminderUseCase = ComputeNextPunchReminderUseCase()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CentralHubUiState())
    val uiState: StateFlow<CentralHubUiState> = _uiState.asStateFlow()

    init {
        val currentYear = LocalDateTime.now().year
        viewModelScope.launch {
            combine(
                timeCardRepository.observeTimeCards(),
                punchReceiptRepository.observeReceipts(),
                holidayRepository.observeHolidaysForYear(currentYear),
                reminderConfigRepository.observeConfig(),
                userProfileRepository.observeProfile()
            ) { sheets, receipts, holidays, config, profile ->
                val next = computeNextReminderUseCase.computeNextReminder(
                    now = LocalDateTime.now(),
                    config = config,
                    collectedReceipts = receipts,
                    holidaysByIsoDate = holidays.associateBy { it.date }
                )
                CentralSnapshot(
                    sheets = sheets.sortedByDescending { it.referenceYearMonth },
                    receiptsCount = receipts.size,
                    holidaysCount = holidays.size,
                    config = config,
                    nextReminder = next,
                    profile = profile
                )
            }.collect { snap ->
                _uiState.update { state ->
                    state.copy(
                        importedSheets = snap.sheets,
                        receiptsCount = snap.receiptsCount,
                        holidaysCount = snap.holidaysCount,
                        reminderConfig = snap.config,
                        nextReminder = snap.nextReminder,
                        profile = snap.profile
                    )
                }
            }
        }
    }

    private data class CentralSnapshot(
        val sheets: List<TimeCardSheet>,
        val receiptsCount: Int,
        val holidaysCount: Int,
        val config: PunchReminderConfig,
        val nextReminder: NextPunchReminder?,
        val profile: UserEmailProfile
    )

    /**
     * Detecta automaticamente se o PDF selecionado é:
     * - Espelho de Ponto (homologa no Banco)
     * - Justificativa do RH RVE0202R (abre automaticamente na aba Justificar pré-preenchido)
     * - Comprovantes PontoWeb (coleta para Ponto + Previsão)
     */
    fun importAnyPdfBytes(
        pdfBytes: ByteArray,
        onJustificationPdfDetected: (ByteArray) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isImporting = true, statusMessage = "Identificando tipo de documento PDF...", isError = false)
            }
            val extracted = pdfTextExtractor.extractText(pdfBytes)
            val rawText = extracted.getOrDefault("")
            val detected = PdfDocumentTypeDetector.detectFromText(rawText)

            when (detected) {
                DetectedPdfDocumentType.PUNCH_RECEIPTS -> {
                    punchReceiptRepository.extractAndParsePdfBytes(pdfBytes, PunchReceiptSource.PDF_IMPORT).fold(
                        onSuccess = { parsed ->
                            val added = punchReceiptRepository.saveReceipts(parsed)
                            if (_uiState.value.reminderConfig.enabled) {
                                reminderController.rescheduleNextReminder()
                            }
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    statusMessage = "Comprovantes PontoWeb detectados: $added novo(s) salvo(s) (${parsed.size} no arquivo).",
                                    isError = false
                                )
                            }
                        },
                        onFailure = { err ->
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    statusMessage = err.message ?: "Falha ao importar comprovantes.",
                                    isError = true
                                )
                            }
                        }
                    )
                }
                DetectedPdfDocumentType.JUSTIFICATION_REPORT -> {
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            statusMessage = "Relatório de Justificativa (RVE0202R) identificado — abrindo na aba Justificar.",
                            isError = false
                        )
                    }
                    onJustificationPdfDetected(pdfBytes)
                }
                DetectedPdfDocumentType.ESPELHO_PONTO,
                DetectedPdfDocumentType.UNKNOWN -> {
                    timeCardRepository.extractAndParsePdfBytes(pdfBytes).fold(
                        onSuccess = { sheet ->
                            timeCardRepository.saveTimeCard(sheet)
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    statusMessage = "Espelho de Ponto ${sheet.referenceYearMonth} homologado no Banco de Horas!",
                                    isError = false
                                )
                            }
                        },
                        onFailure = {
                            // Tenta fallback para comprovantes caso o sortByPosition=false encontre NSRs
                            punchReceiptRepository.extractAndParsePdfBytes(pdfBytes, PunchReceiptSource.PDF_IMPORT).fold(
                                onSuccess = { parsed ->
                                    val added = punchReceiptRepository.saveReceipts(parsed)
                                    _uiState.update {
                                        it.copy(
                                            isImporting = false,
                                            statusMessage = "Comprovantes PontoWeb detectados: $added novo(s) salvo(s).",
                                            isError = false
                                        )
                                    }
                                },
                                onFailure = {
                                    _uiState.update {
                                        it.copy(
                                            isImporting = false,
                                            statusMessage = "Formato de PDF não reconhecido (Espelho de Ponto, RVE0202R ou Comprovante PontoWeb).",
                                            isError = true
                                        )
                                    }
                                }
                            )
                        }
                    )
                }
            }
        }
    }

    fun importDemoTimeCards() {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, statusMessage = null, isError = false) }
            val parser = EspelhoPontoTextParser()
            var count = 0
            SampleEspelhoFixtures.ALL_SAMPLES.forEach { (_, text) ->
                parser.parse(text).onSuccess { sheet ->
                    timeCardRepository.saveTimeCard(sheet)
                    count++
                }
            }
            _uiState.update {
                it.copy(
                    isImporting = false,
                    statusMessage = "$count espelhos de exemplo carregados.",
                    isError = false
                )
            }
        }
    }

    fun toggleExpandSheet(yearMonth: String) {
        _uiState.update {
            it.copy(expandedSheetMonth = if (it.expandedSheetMonth == yearMonth) null else yearMonth)
        }
    }

    fun deleteTimeCard(yearMonth: String) {
        viewModelScope.launch {
            timeCardRepository.deleteTimeCard(yearMonth)
            _uiState.update {
                it.copy(statusMessage = "Espelho $yearMonth removido.", isError = false)
            }
        }
    }

    fun syncHolidays() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingHolidays = true, statusMessage = null, isError = false) }
            holidayRepository.syncHolidaysIfNeeded(
                year = LocalDateTime.now().year,
                stateUf = "SP",
                cityName = _uiState.value.profile.city.ifBlank { "Franca" },
                forceRefresh = true
            ).fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            isSyncingHolidays = false,
                            statusMessage = "${list.size} feriados sincronizados.",
                            isError = false
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSyncingHolidays = false,
                            statusMessage = "Falha ao sincronizar feriados: ${err.message}",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    fun setRemindersEnabled(enabled: Boolean) = updateReminderConfig { it.copy(enabled = enabled) }
    fun setScaleCode(scaleCode: String) = updateReminderConfig { it.copy(scaleCode = scaleCode) }
    fun setLeadMinutes(leadMinutes: Int) = updateReminderConfig { it.copy(leadMinutes = leadMinutes) }
    fun setSkipHolidays(skip: Boolean) = updateReminderConfig { it.copy(skipHolidays = skip) }
    fun setSkipCompensations(skip: Boolean) = updateReminderConfig { it.copy(skipCompensations = skip) }

    fun sendTestNotification() {
        reminderController.sendTestNotification()
        _uiState.update {
            it.copy(statusMessage = "Notificação de teste enviada.", isError = false)
        }
    }

    fun saveProfile(updated: UserEmailProfile) {
        viewModelScope.launch {
            userProfileRepository.saveProfile(updated)
            _uiState.update {
                it.copy(statusMessage = "Perfil salvo para cartas oficiais e e-mails.", isError = false)
            }
        }
    }

    private fun updateReminderConfig(transform: (PunchReminderConfig) -> PunchReminderConfig) {
        viewModelScope.launch {
            val updated = transform(_uiState.value.reminderConfig)
            reminderConfigRepository.saveConfig(updated)
            if (updated.enabled) {
                val next = reminderController.rescheduleNextReminder()
                val msg = if (next != null) {
                    "Alertas ativos · próximo às ${next.triggerTimeFormatted} (${next.slotLabel.title})."
                } else {
                    "Alertas ativos."
                }
                _uiState.update { it.copy(statusMessage = msg, isError = false) }
            } else {
                reminderController.cancelReminders()
                _uiState.update { it.copy(statusMessage = "Alertas de marcação desativados.", isError = false) }
            }
        }
    }
}
