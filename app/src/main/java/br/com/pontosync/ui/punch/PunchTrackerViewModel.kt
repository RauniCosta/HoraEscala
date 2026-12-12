package br.com.pontosync.ui.punch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.pontosync.data.local.InMemoryPunchReminderConfigRepository
import br.com.pontosync.data.reminder.NoOpPunchReminderController
import br.com.pontosync.data.repository.InMemoryPreJustificationRepository
import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.DailyPunchTrackingSummary
import br.com.pontosync.domain.model.DetectedMonthDeviation
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.NextPunchReminder
import br.com.pontosync.domain.model.PreJustificationDraft
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.parser.PunchReceiptParser
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.PreJustificationRepository
import br.com.pontosync.domain.repository.PunchReceiptRepository
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import br.com.pontosync.domain.repository.PunchReminderController
import br.com.pontosync.domain.usecase.BuildPreJustificationsAndForecastUseCase
import br.com.pontosync.domain.usecase.ComputeNextPunchReminderUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

data class PunchTrackerUiState(
    val config: PunchReminderConfig = PunchReminderConfig(),
    val todayTracking: DailyPunchTrackingSummary? = null,
    val nextReminder: NextPunchReminder? = null,
    val monthDeviations: List<DetectedMonthDeviation> = emptyList(),
    val expandedDeviationIso: String? = null,
    val dailyHistory: List<DailyPunchTrackingSummary> = emptyList(),
    val totalReceiptsCount: Int = 0,
    val expandedDayIso: String? = null,
    val isImporting: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val portalCaptureBanner: String? = null
)

class PunchTrackerViewModel(
    private val receiptRepository: PunchReceiptRepository,
    private val configRepository: PunchReminderConfigRepository = InMemoryPunchReminderConfigRepository(),
    private val holidayRepository: HolidayRepository,
    private val compensationRepository: CompensationRepository,
    private val reminderController: PunchReminderController = NoOpPunchReminderController(),
    private val parser: PunchReceiptParser = PunchReceiptParser(),
    private val computeUseCase: ComputeNextPunchReminderUseCase = ComputeNextPunchReminderUseCase(),
    private val preJustificationRepository: PreJustificationRepository = InMemoryPreJustificationRepository(),
    private val buildForecastUseCase: BuildPreJustificationsAndForecastUseCase = BuildPreJustificationsAndForecastUseCase(computeUseCase),
    private val nowProvider: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(PunchTrackerUiState())
    val uiState: StateFlow<PunchTrackerUiState> = _uiState.asStateFlow()

    init {
        val currentYear = nowProvider().year
        viewModelScope.launch {
            combine(
                receiptRepository.observeReceipts(),
                configRepository.observeConfig(),
                holidayRepository.observeHolidaysForYear(currentYear),
                compensationRepository.observeCompensations(),
                preJustificationRepository.observeDrafts()
            ) { receipts, config, holidays, compensations, drafts ->
                buildSnapshot(receipts, config, holidays, compensations, drafts)
            }.collect { snapshot ->
                _uiState.update { current ->
                    current.copy(
                        config = snapshot.config,
                        todayTracking = snapshot.todayTracking,
                        nextReminder = snapshot.nextReminder,
                        monthDeviations = snapshot.monthDeviations,
                        dailyHistory = snapshot.dailyHistory,
                        totalReceiptsCount = snapshot.totalReceiptsCount
                    )
                }
            }
        }
    }

    fun captureReceiptText(
        rawText: String,
        source: PunchReceiptSource = PunchReceiptSource.WEBVIEW_AUTO
    ) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            parser.parse(rawText, source, nowMillis).fold(
                onSuccess = { parsed ->
                    persistAndReportReceipts(parsed, fromPortal = source == PunchReceiptSource.WEBVIEW_AUTO)
                },
                onFailure = { err ->
                    if (source != PunchReceiptSource.WEBVIEW_AUTO) {
                        _uiState.update {
                            it.copy(
                                statusMessage = err.message ?: "Não foi possível ler o comprovante.",
                                isError = true
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                portalCaptureBanner = "Nenhum comprovante com NSR encontrado na tela atual."
                            )
                        }
                    }
                }
            )
        }
    }

    fun importReceiptPdfBytes(
        pdfBytes: ByteArray,
        source: PunchReceiptSource = PunchReceiptSource.PDF_IMPORT
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isImporting = true, statusMessage = "Lendo comprovante(s) do PDF...", isError = false)
            }
            receiptRepository.extractAndParsePdfBytes(pdfBytes, source).fold(
                onSuccess = { parsed ->
                    _uiState.update { it.copy(isImporting = false) }
                    persistAndReportReceipts(
                        parsed = parsed,
                        fromPortal = source == PunchReceiptSource.WEBVIEW_DOWNLOAD
                    )
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            statusMessage = err.message ?: "Não foi possível extrair comprovantes do PDF.",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    fun deleteReceipt(nsr: String) {
        viewModelScope.launch {
            receiptRepository.deleteReceipt(nsr)
            if (_uiState.value.config.enabled) {
                reminderController.rescheduleNextReminder()
            }
            _uiState.update {
                it.copy(statusMessage = "Comprovante NSR $nsr removido.", isError = false)
            }
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        updateConfig { it.copy(enabled = enabled) }
    }

    fun setScaleCode(scaleCode: String) {
        updateConfig { it.copy(scaleCode = scaleCode) }
    }

    fun setLeadMinutes(leadMinutes: Int) {
        updateConfig { it.copy(leadMinutes = leadMinutes.coerceIn(0, 60)) }
    }

    fun setSkipHolidays(skip: Boolean) {
        updateConfig { it.copy(skipHolidays = skip) }
    }

    fun setSkipCompensations(skip: Boolean) {
        updateConfig { it.copy(skipCompensations = skip) }
    }

    fun sendTestNotification() {
        reminderController.sendTestNotification()
        _uiState.update {
            it.copy(
                statusMessage = "Notificação de teste enviada. Toque nela para abrir o PontoWeb.",
                isError = false
            )
        }
    }

    fun toggleExpandDay(isoDate: String) {
        _uiState.update { state ->
            val next = if (state.expandedDayIso == isoDate) null else isoDate
            state.copy(expandedDayIso = next)
        }
    }

    fun toggleExpandDeviation(isoDate: String) {
        _uiState.update { state ->
            val next = if (state.expandedDeviationIso == isoDate) null else isoDate
            state.copy(expandedDeviationIso = next)
        }
    }

    fun savePreJustification(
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
                    statusMessage = "Pré-justificativa salva — será preenchida automaticamente ao subir o PDF do RH.",
                    isError = false
                )
            }
        }
    }

    private fun formatTimeInput(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(4)
        return when {
            digits.length <= 2 -> digits
            else -> "${digits.substring(0, 2)}:${digits.substring(2)}"
        }
    }

    fun clearPortalBanner() {
        _uiState.update { it.copy(portalCaptureBanner = null) }
    }

    private fun updateConfig(transform: (PunchReminderConfig) -> PunchReminderConfig) {
        viewModelScope.launch {
            val updated = transform(_uiState.value.config)
            configRepository.saveConfig(updated)
            if (updated.enabled) {
                val scheduled = reminderController.rescheduleNextReminder()
                val msg = if (scheduled != null) {
                    "Lembretes ativos · próximo alerta às ${scheduled.triggerTimeFormatted} (${scheduled.slotLabel.title})."
                } else {
                    "Lembretes ativos."
                }
                _uiState.update { it.copy(statusMessage = msg, isError = false) }
            } else {
                reminderController.cancelReminders()
                _uiState.update { it.copy(statusMessage = "Lembretes de marcação desativados.", isError = false) }
            }
        }
    }

    private suspend fun persistAndReportReceipts(
        parsed: List<PunchReceipt>,
        fromPortal: Boolean
    ) {
        val newlyAdded = receiptRepository.saveReceipts(parsed)
        if (_uiState.value.config.enabled) {
            reminderController.rescheduleNextReminder()
        }
        val latest = parsed.last()
        val message = when {
            newlyAdded == 1 -> "Comprovante capturado · ${latest.time} (NSR ${latest.nsr})."
            newlyAdded > 1 -> "$newlyAdded novos comprovantes importados (${parsed.size} no arquivo)."
            parsed.size == 1 -> "Comprovante NSR ${latest.nsr} (${latest.time}) já estava salvo."
            else -> "Todos os ${parsed.size} comprovantes já estavam salvos."
        }
        _uiState.update {
            it.copy(
                statusMessage = message,
                isError = false,
                portalCaptureBanner = if (fromPortal) message else it.portalCaptureBanner
            )
        }
    }

    private data class Snapshot(
        val config: PunchReminderConfig,
        val todayTracking: DailyPunchTrackingSummary,
        val nextReminder: NextPunchReminder?,
        val monthDeviations: List<DetectedMonthDeviation>,
        val dailyHistory: List<DailyPunchTrackingSummary>,
        val totalReceiptsCount: Int
    )

    private fun buildSnapshot(
        receipts: List<PunchReceipt>,
        config: PunchReminderConfig,
        holidays: List<Holiday>,
        compensations: List<CompensationRequest>,
        drafts: List<PreJustificationDraft>
    ): Snapshot {
        val now = nowProvider()
        val today = now.toLocalDate()
        val holidaysMap = holidays.associateBy { it.date }
        val compensationsMap = compensations.associateBy { it.targetDate }
        val receiptsByDate = receipts.groupBy { it.isoDate }
        val draftsByDate = drafts.associateBy { it.isoDate }

        val todayTracking = computeUseCase.buildDailyTracking(
            date = today,
            receiptsForDate = receiptsByDate[today.toString()].orEmpty(),
            scaleCode = config.scaleCode,
            holiday = if (config.skipHolidays) holidaysMap[today.toString()] else null,
            scheduledCompensation = if (config.skipCompensations) compensationsMap[today.toString()] else null
        )

        val nextReminder = computeUseCase.computeNextReminder(
            now = now,
            config = config,
            collectedReceipts = receipts,
            holidaysByIsoDate = holidaysMap,
            compensationsByIsoDate = compensationsMap
        )

        // Usa o mês mais recente com comprovantes (ou o mês atual) para preparar pré-justificativas
        val targetYearMonth = receipts.maxByOrNull { it.isoDate }
            ?.referenceYearMonth
            ?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
            ?: YearMonth.from(today)

        val monthDeviations = buildForecastUseCase.detectMonthDeviations(
            yearMonth = targetYearMonth,
            today = today,
            receipts = receipts,
            draftsByIsoDate = draftsByDate,
            scaleCode = config.scaleCode,
            holidaysByIsoDate = holidaysMap,
            compensationsByIsoDate = compensationsMap
        )

        val dailyHistory = receiptsByDate.entries
            .sortedByDescending { it.key }
            .mapNotNull { (isoDate, dayReceipts) ->
                val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return@mapNotNull null
                computeUseCase.buildDailyTracking(
                    date = date,
                    receiptsForDate = dayReceipts,
                    scaleCode = config.scaleCode,
                    holiday = holidaysMap[isoDate],
                    scheduledCompensation = compensationsMap[isoDate]
                )
            }

        return Snapshot(
            config = config,
            todayTracking = todayTracking,
            nextReminder = nextReminder,
            monthDeviations = monthDeviations,
            dailyHistory = dailyHistory,
            totalReceiptsCount = receipts.size
        )
    }
}
