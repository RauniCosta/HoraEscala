package br.com.pontosync.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.pontosync.data.local.InMemoryPunchReminderConfigRepository
import br.com.pontosync.data.repository.InMemoryPunchReceiptRepository
import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.MonthForecastSummary
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.parser.EspelhoPontoTextParser
import br.com.pontosync.domain.parser.SampleEspelhoFixtures
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.PunchReceiptRepository
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import br.com.pontosync.domain.repository.TimeCardRepository
import br.com.pontosync.domain.usecase.BuildPreJustificationsAndForecastUseCase
import br.com.pontosync.domain.usecase.CalculateHourBalanceUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val sheets: List<TimeCardSheet> = emptyList(),
    val scheduledCompensations: List<CompensationRequest> = emptyList(),
    val balanceReport: OverallBalanceReport = OverallBalanceReport(
        months = emptyList(),
        totalNormalMinutesV003 = 0,
        totalCreditMinutesV154 = 0,
        totalNightMinutesV171 = 0,
        totalDelayMinutesD036 = 0,
        totalCompensatedMinutesC502 = 0,
        totalNetSheetMinutes = 0,
        plannedCompensationMinutes = 0,
        availableMinutesToSchedule = 0
    ),
    val openForecastMonths: List<MonthForecastSummary> = emptyList(),
    val homologationComparisons: Map<String, MonthForecastSummary> = emptyMap(),
    val openForecastNetMinutes: Int = 0,
    val activeScaleCode: String = PunchReminderConfig.DEFAULT_SCALE_CODE,
    val expandedYearMonth: String? = null
) {
    val projectedAvailableMinutes: Int
        get() = balanceReport.availableMinutesToSchedule + openForecastNetMinutes

    val formattedProjectedBalance: String
        get() = DurationFormatter.formatSignedMinutes(projectedAvailableMinutes)

    val formattedOpenForecastNet: String
        get() = DurationFormatter.formatSignedMinutes(openForecastNetMinutes)
}

class DashboardViewModel(
    private val timeCardRepository: TimeCardRepository,
    private val compensationRepository: CompensationRepository,
    private val calculateHourBalanceUseCase: CalculateHourBalanceUseCase,
    punchReceiptRepository: PunchReceiptRepository = InMemoryPunchReceiptRepository(),
    reminderConfigRepository: PunchReminderConfigRepository = InMemoryPunchReminderConfigRepository(),
    private val buildForecastUseCase: BuildPreJustificationsAndForecastUseCase = BuildPreJustificationsAndForecastUseCase()
) : ViewModel() {

    private val expandedMonthFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        timeCardRepository.observeTimeCards(),
        compensationRepository.observeCompensations(),
        punchReceiptRepository.observeReceipts(),
        reminderConfigRepository.observeConfig(),
        expandedMonthFlow
    ) { sheets, compensations, receipts, config, expanded ->
        val sortedSheets = sheets.sortedByDescending { it.referenceYearMonth }
        val sortedCompensations = compensations.sortedBy { it.targetDate }
        val report = calculateHourBalanceUseCase(sheets, compensations)
        val effectiveScale = sortedSheets.firstOrNull()?.schedules?.firstOrNull()?.scaleCode ?: config.scaleCode
        val allForecasts = buildForecastUseCase.buildMonthlyForecasts(
            receipts = receipts,
            homologatedSheets = sortedSheets,
            scaleCode = effectiveScale,
            compensationsByIsoDate = sortedCompensations.associateBy { it.targetDate },
            calculateBalanceUseCase = calculateHourBalanceUseCase
        )
        val openForecasts = allForecasts.filter { !it.isHomologated }
        val homologatedComparisons = allForecasts.filter { it.isHomologated }.associateBy { it.referenceYearMonth }
        val openNetMinutes = openForecasts.sumOf { it.estimatedNetMinutes }

        DashboardUiState(
            sheets = sortedSheets,
            scheduledCompensations = sortedCompensations,
            balanceReport = report,
            openForecastMonths = openForecasts,
            homologationComparisons = homologatedComparisons,
            openForecastNetMinutes = openNetMinutes,
            activeScaleCode = effectiveScale,
            expandedYearMonth = expanded
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun toggleExpandMonth(yearMonth: String) {
        expandedMonthFlow.value = if (expandedMonthFlow.value == yearMonth) null else yearMonth
    }

    fun deleteTimeCard(yearMonth: String) {
        viewModelScope.launch {
            timeCardRepository.deleteTimeCard(yearMonth)
        }
    }

    fun deleteCompensation(id: Long) {
        viewModelScope.launch {
            compensationRepository.deleteCompensation(id)
        }
    }

    fun seedDemoSheetsIfEmpty() {
        viewModelScope.launch {
            val parser = EspelhoPontoTextParser()
            SampleEspelhoFixtures.ALL_SAMPLES.forEach { (_, rawText) ->
                parser.parse(rawText).onSuccess { sheet ->
                    timeCardRepository.saveTimeCard(sheet)
                }
            }
        }
    }
}
