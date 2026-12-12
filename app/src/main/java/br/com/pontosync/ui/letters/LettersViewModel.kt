package br.com.pontosync.ui.letters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.pontosync.data.local.InMemoryPunchReminderConfigRepository
import br.com.pontosync.data.local.InMemoryUserProfileRepository
import br.com.pontosync.data.pdf.FakeOfficialLetterPdfService
import br.com.pontosync.data.pdf.OfficialLetterPdfService
import br.com.pontosync.data.repository.InMemoryPreJustificationRepository
import br.com.pontosync.data.repository.InMemoryPunchReceiptRepository
import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.CreditCompensationMode
import br.com.pontosync.domain.model.DebitCompensationMode
import br.com.pontosync.domain.model.DebitIncidentItem
import br.com.pontosync.domain.model.DebitShiftDirection
import br.com.pontosync.domain.model.FixedScaleWeekdayResolver
import br.com.pontosync.domain.model.GeneratedOfficialLetter
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.OfficialLetterRequest
import br.com.pontosync.domain.model.OfficialLetterType
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.model.PartialDayDirection
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.UserEmailProfile
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.PreJustificationRepository
import br.com.pontosync.domain.repository.PunchReceiptRepository
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import br.com.pontosync.domain.repository.TimeCardRepository
import br.com.pontosync.domain.repository.UserProfileRepository
import br.com.pontosync.domain.usecase.BuildPreJustificationsAndForecastUseCase
import br.com.pontosync.domain.usecase.CalculateHourBalanceUseCase
import br.com.pontosync.domain.usecase.CoordinatorSharePayload
import br.com.pontosync.domain.usecase.GenerateOfficialLetterUseCase
import br.com.pontosync.domain.usecase.ScheduleCompensationUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class LettersUiState(
    val selectedType: OfficialLetterType = OfficialLetterType.CREDIT_COMPENSATION,
    val displayedYearMonth: String = YearMonth.now().toString(),
    val activeScaleCode: String = PunchReminderConfig.DEFAULT_SCALE_CODE,
    val profile: UserEmailProfile = UserEmailProfile(),
    val balanceReport: OverallBalanceReport? = null,
    val openForecastNetMinutes: Int = 0,
    val holidays: List<Holiday> = emptyList(),
    val scheduledCompensations: List<CompensationRequest> = emptyList(),
    // Modelo 1 (Crédito)
    val creditMode: CreditCompensationMode = CreditCompensationMode.SPECIFIC_DAYS,
    val selectedDates: Set<String> = emptySet(),
    val periodStartIso: String = LocalDate.now().plusDays(1).toString(),
    val periodEndIso: String = LocalDate.now().plusDays(5).toString(),
    val manualTotalHours: String = "04",
    val manualTotalMinutes: String = "00",
    val partialDailyHours: String = "01",
    val partialDailyMinutes: String = "00",
    val partialDirection: PartialDayDirection = PartialDayDirection.LEAVE_EARLIER,
    // Modelo 2 (Débito)
    val debitMode: DebitCompensationMode = DebitCompensationMode.DATE_PERIOD,
    val debitDailyHours: String = "01",
    val debitDailyMinutes: String = "00",
    val debitDirection: DebitShiftDirection = DebitShiftDirection.LEAVE_LATER,
    val confirmedNoMealBreak: Boolean = false,
    // Modelo 3 (Faltas/Atrasos > 15 min)
    val incidents: List<DebitIncidentItem> = emptyList(),
    val newIncidentDateIso: String = LocalDate.now().minusDays(1).toString(),
    val newIncidentMinutes: String = "30",
    val newIncidentKind: String = "atraso",
    val fallbackCompensationPeriod: String = "",
    // Saída
    val previewLetter: GeneratedOfficialLetter? = null,
    val isExportingPdf: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
) {
    val availableCreditMinutes: Int
        get() = (balanceReport?.availableMinutesToSchedule ?: 0) + openForecastNetMinutes

    val selectedDaysTotalMinutes: Int
        get() = selectedDates.sumOf { iso ->
            FixedScaleWeekdayResolver.resolveForDate(iso, activeScaleCode).workloadMinutes
        }
}

class LettersViewModel(
    timeCardRepository: TimeCardRepository,
    private val holidayRepository: HolidayRepository,
    private val compensationRepository: CompensationRepository,
    private val calculateHourBalanceUseCase: CalculateHourBalanceUseCase,
    private val scheduleCompensationUseCase: ScheduleCompensationUseCase,
    private val userProfileRepository: UserProfileRepository = InMemoryUserProfileRepository(),
    private val punchReceiptRepository: PunchReceiptRepository = InMemoryPunchReceiptRepository(),
    private val preJustificationRepository: PreJustificationRepository = InMemoryPreJustificationRepository(),
    private val reminderConfigRepository: PunchReminderConfigRepository = InMemoryPunchReminderConfigRepository(),
    private val generateOfficialLetterUseCase: GenerateOfficialLetterUseCase = GenerateOfficialLetterUseCase(),
    private val letterPdfService: OfficialLetterPdfService = FakeOfficialLetterPdfService(),
    private val buildForecastUseCase: BuildPreJustificationsAndForecastUseCase = BuildPreJustificationsAndForecastUseCase(),
    private val todayProvider: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val formState = MutableStateFlow(
        LettersUiState(
            displayedYearMonth = YearMonth.from(todayProvider()).toString(),
            periodStartIso = todayProvider().plusDays(1).toString(),
            periodEndIso = todayProvider().plusDays(5).toString(),
            newIncidentDateIso = todayProvider().minusDays(1).toString()
        )
    )
    private val customIncidentsEdited = MutableStateFlow(false)

    private val dataSourcesFlow = combine(
        timeCardRepository.observeTimeCards(),
        holidayRepository.observeHolidaysForYear(todayProvider().year),
        compensationRepository.observeCompensations(),
        userProfileRepository.observeProfile(),
        combine(
            punchReceiptRepository.observeReceipts(),
            preJustificationRepository.observeDrafts(),
            reminderConfigRepository.observeConfig()
        ) { receipts, drafts, config -> Triple(receipts, drafts, config) }
    ) { sheets, holidays, compensations, profile, (receipts, drafts, config) ->
        val today = todayProvider()
        val balance = calculateHourBalanceUseCase(sheets, compensations)
        val scaleCode = sheets.maxByOrNull { it.referenceYearMonth }
            ?.schedules?.firstOrNull()?.scaleCode ?: config.scaleCode
        val openForecastNet = buildForecastUseCase.buildMonthlyForecasts(
            receipts = receipts,
            homologatedSheets = sheets,
            scaleCode = scaleCode,
            holidaysByIsoDate = holidays.associateBy { it.date },
            compensationsByIsoDate = compensations.associateBy { it.targetDate },
            calculateBalanceUseCase = calculateHourBalanceUseCase
        ).filter { !it.isHomologated }.sumOf { it.estimatedNetMinutes }

        val targetYm = receipts.maxByOrNull { it.isoDate }
            ?.referenceYearMonth
            ?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
            ?: YearMonth.from(today)
        val deviations = buildForecastUseCase.detectMonthDeviations(
            yearMonth = targetYm,
            today = today,
            receipts = receipts,
            draftsByIsoDate = drafts.associateBy { it.isoDate },
            scaleCode = scaleCode,
            holidaysByIsoDate = holidays.associateBy { it.date },
            compensationsByIsoDate = compensations.associateBy { it.targetDate }
        )
        val autoIncidents = buildForecastUseCase.extractDebitIncidentsForModel3(
            document = null,
            fillDate = today,
            deviations = deviations
        )

        DataSnapshot(
            balance = balance,
            openForecastNetMinutes = openForecastNet,
            scaleCode = scaleCode,
            holidays = holidays,
            compensations = compensations.sortedBy { it.targetDate },
            profile = profile,
            autoIncidents = autoIncidents
        )
    }

    val uiState: StateFlow<LettersUiState> = combine(formState, dataSourcesFlow) { form, data ->
        val resolvedIncidents = if (customIncidentsEdited.value || form.incidents.isNotEmpty()) {
            form.incidents
        } else {
            data.autoIncidents
        }
        val selectedDaysMinutes = form.selectedDates.sumOf { iso ->
            FixedScaleWeekdayResolver.resolveForDate(iso, data.scaleCode).workloadMinutes
        }
        val manualTotal = parseHm(form.manualTotalHours, form.manualTotalMinutes)
        val effectiveCreditTotal = if (form.creditMode == CreditCompensationMode.SPECIFIC_DAYS) {
            selectedDaysMinutes
        } else {
            manualTotal
        }
        val effectiveDebitTotal = if (form.debitMode == DebitCompensationMode.SPECIFIC_DAYS) {
            selectedDaysMinutes
        } else {
            manualTotal
        }
        val totalMinutesForLetter = when (form.selectedType) {
            OfficialLetterType.CREDIT_COMPENSATION -> effectiveCreditTotal
            OfficialLetterType.DEBIT_COMPENSATION -> effectiveDebitTotal
            OfficialLetterType.DEBIT_ABSENCES_DELAYS -> resolvedIncidents.filter { it.selected }.sumOf { it.durationMinutes }
        }
        val availableCredit = data.balance.availableMinutesToSchedule + data.openForecastNetMinutes

        val letterRequest = OfficialLetterRequest(
            type = form.selectedType,
            issueDate = todayProvider(),
            city = data.profile.city,
            unitDepartment = data.profile.unitDepartment,
            employeeName = data.profile.employeeName,
            employeeId = data.profile.employeeId,
            creditMode = form.creditMode,
            selectedDates = form.selectedDates.sorted(),
            periodStartIso = form.periodStartIso,
            periodEndIso = form.periodEndIso,
            totalMinutes = totalMinutesForLetter,
            partialDailyMinutes = parseHm(form.partialDailyHours, form.partialDailyMinutes),
            partialDirection = form.partialDirection,
            debitMode = form.debitMode,
            debitDailyMinutes = parseHm(form.debitDailyHours, form.debitDailyMinutes),
            debitDirection = form.debitDirection,
            confirmedNoMealBreakCompensation = form.confirmedNoMealBreak,
            incidents = resolvedIncidents,
            availableCreditMinutes = availableCredit,
            fallbackCompensationPeriod = form.fallbackCompensationPeriod
        )
        val preview = generateOfficialLetterUseCase(letterRequest)

        form.copy(
            activeScaleCode = data.scaleCode,
            profile = data.profile,
            balanceReport = data.balance,
            openForecastNetMinutes = data.openForecastNetMinutes,
            holidays = data.holidays,
            scheduledCompensations = data.compensations,
            incidents = resolvedIncidents,
            previewLetter = preview
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LettersUiState()
    )

    private data class DataSnapshot(
        val balance: OverallBalanceReport,
        val openForecastNetMinutes: Int,
        val scaleCode: String,
        val holidays: List<Holiday>,
        val compensations: List<CompensationRequest>,
        val profile: UserEmailProfile,
        val autoIncidents: List<DebitIncidentItem>
    )

    fun selectLetterType(type: OfficialLetterType) {
        formState.update { it.copy(selectedType = type, statusMessage = null, isError = false) }
    }

    fun preloadIncidentsForModel3(incidents: List<DebitIncidentItem>) {
        customIncidentsEdited.value = true
        formState.update {
            it.copy(
                selectedType = OfficialLetterType.DEBIT_ABSENCES_DELAYS,
                incidents = incidents,
                statusMessage = "${incidents.size} ocorrência(s) importada(s) da Justificativa para a Carta Modelo 3.",
                isError = false
            )
        }
    }

    fun selectCreditMode(mode: CreditCompensationMode) {
        formState.update { it.copy(creditMode = mode, statusMessage = null, isError = false) }
    }

    fun selectDebitMode(mode: DebitCompensationMode) {
        formState.update { it.copy(debitMode = mode, statusMessage = null, isError = false) }
    }

    fun changeCalendarMonth(offsetMonths: Long) {
        formState.update { state ->
            val ym = runCatching { YearMonth.parse(state.displayedYearMonth) }
                .getOrDefault(YearMonth.from(todayProvider()))
            state.copy(displayedYearMonth = ym.plusMonths(offsetMonths).toString())
        }
    }

    fun toggleCalendarDate(isoDate: String) {
        formState.update { state ->
            val updated = if (isoDate in state.selectedDates) {
                state.selectedDates - isoDate
            } else {
                state.selectedDates + isoDate
            }
            state.copy(selectedDates = updated, statusMessage = null, isError = false)
        }
    }

    fun updatePeriodStart(value: String) {
        formState.update { it.copy(periodStartIso = value, statusMessage = null, isError = false) }
    }

    fun updatePeriodEnd(value: String) {
        formState.update { it.copy(periodEndIso = value, statusMessage = null, isError = false) }
    }

    fun updateManualTotal(hours: String, minutes: String) {
        formState.update {
            it.copy(
                manualTotalHours = hours.filter { ch -> ch.isDigit() }.take(3),
                manualTotalMinutes = minutes.filter { ch -> ch.isDigit() }.take(2),
                statusMessage = null,
                isError = false
            )
        }
    }

    fun updatePartialDaily(hours: String, minutes: String) {
        formState.update {
            it.copy(
                partialDailyHours = hours.filter { ch -> ch.isDigit() }.take(2),
                partialDailyMinutes = minutes.filter { ch -> ch.isDigit() }.take(2),
                statusMessage = null,
                isError = false
            )
        }
    }

    fun selectPartialDirection(direction: PartialDayDirection) {
        formState.update { it.copy(partialDirection = direction, statusMessage = null, isError = false) }
    }

    fun updateDebitDaily(hours: String, minutes: String) {
        formState.update {
            it.copy(
                debitDailyHours = hours.filter { ch -> ch.isDigit() }.take(2),
                debitDailyMinutes = minutes.filter { ch -> ch.isDigit() }.take(2),
                statusMessage = null,
                isError = false
            )
        }
    }

    fun selectDebitDirection(direction: DebitShiftDirection) {
        formState.update { it.copy(debitDirection = direction, statusMessage = null, isError = false) }
    }

    fun setConfirmedNoMealBreak(confirmed: Boolean) {
        formState.update { it.copy(confirmedNoMealBreak = confirmed, statusMessage = null, isError = false) }
    }

    fun toggleIncidentSelected(isoDate: String) {
        customIncidentsEdited.value = true
        formState.update { state ->
            val updated = state.incidents.map { item ->
                if (item.isoDate == isoDate) item.copy(selected = !item.selected) else item
            }
            state.copy(incidents = updated, statusMessage = null, isError = false)
        }
    }

    fun updateNewIncidentDraft(dateIso: String, minutes: String, kind: String) {
        formState.update {
            it.copy(
                newIncidentDateIso = dateIso,
                newIncidentMinutes = minutes.filter { ch -> ch.isDigit() }.take(3),
                newIncidentKind = kind
            )
        }
    }

    fun addManualIncident() {
        val state = formState.value
        val mins = state.newIncidentMinutes.toIntOrNull() ?: 0
        if (mins <= 15 && state.newIncidentKind == "atraso") {
            formState.update {
                it.copy(
                    statusMessage = "Conforme a norma, atrasos devem ser superiores a 15 minutos.",
                    isError = true
                )
            }
            return
        }
        if (mins <= 0 || state.newIncidentDateIso.isBlank()) {
            formState.update {
                it.copy(statusMessage = "Informe data e duração válidas.", isError = true)
            }
            return
        }
        customIncidentsEdited.value = true
        val newItem = DebitIncidentItem(
            isoDate = state.newIncidentDateIso.trim(),
            durationMinutes = mins,
            kindLabel = state.newIncidentKind,
            selected = true
        )
        formState.update { current ->
            val currentList = uiState.value.incidents
            current.copy(
                incidents = (currentList.filterNot { it.isoDate == newItem.isoDate && it.kindLabel == newItem.kindLabel } + newItem)
                    .sortedBy { it.isoDate },
                statusMessage = "Ocorrência adicionada à carta.",
                isError = false
            )
        }
    }

    fun updateFallbackCompensationPeriod(value: String) {
        formState.update { it.copy(fallbackCompensationPeriod = value, statusMessage = null, isError = false) }
    }

    fun saveCreditDaysToAgenda() {
        val snap = uiState.value
        if (snap.selectedType != OfficialLetterType.CREDIT_COMPENSATION || snap.selectedDates.isEmpty()) return
        viewModelScope.launch {
            var remaining = snap.availableCreditMinutes
            var saved = 0
            var firstErr: String? = null
            for (iso in snap.selectedDates.sorted()) {
                val shift = FixedScaleWeekdayResolver.resolveForDate(iso, snap.activeScaleCode)
                val res = scheduleCompensationUseCase(
                    targetDate = iso,
                    requestedMinutes = shift.workloadMinutes,
                    availableBalanceMinutes = remaining,
                    justification = "Carta de Compensação (Modelo 1) — ${shift.scheduleDescription}",
                    coordinatorEmail = snap.profile.coordinatorEmail
                )
                res.fold(
                    onSuccess = {
                        remaining -= shift.workloadMinutes
                        saved++
                    },
                    onFailure = { err ->
                        if (firstErr == null) firstErr = err.message
                    }
                )
            }
            formState.update {
                if (saved > 0) {
                    it.copy(
                        statusMessage = "$saved dia(s) salvo(s) na agenda do Banco de Horas.",
                        isError = false
                    )
                } else {
                    it.copy(
                        statusMessage = firstErr ?: "Não foi possível salvar na agenda.",
                        isError = true
                    )
                }
            }
        }
    }

    fun exportOfficialLetterPdf(
        onPdfReady: (pdfBytes: ByteArray, fileName: String, emailPayload: CoordinatorSharePayload) -> Unit
    ) {
        val snap = uiState.value
        val letter = snap.previewLetter ?: return
        if (!letter.isValid) {
            formState.update {
                it.copy(statusMessage = letter.validationErrors.first(), isError = true)
            }
            return
        }

        viewModelScope.launch {
            formState.update { it.copy(isExportingPdf = true, statusMessage = null, isError = false) }
            letterPdfService.renderLetterPdf(letter).fold(
                onSuccess = { pdfBytes ->
                    if (snap.selectedType == OfficialLetterType.CREDIT_COMPENSATION &&
                        snap.creditMode == CreditCompensationMode.SPECIFIC_DAYS &&
                        snap.selectedDates.isNotEmpty()
                    ) {
                        saveCreditDaysToAgenda()
                    }
                    val payload = CoordinatorSharePayload(
                        recipientEmail = snap.profile.coordinatorEmail,
                        subject = letter.emailSubject,
                        body = letter.bodyText
                    )
                    formState.update {
                        it.copy(
                            isExportingPdf = false,
                            statusMessage = "PDF oficial gerado (${letter.fileName}).",
                            isError = false
                        )
                    }
                    onPdfReady(pdfBytes, letter.fileName, payload)
                },
                onFailure = { err ->
                    formState.update {
                        it.copy(
                            isExportingPdf = false,
                            statusMessage = "Falha ao gerar PDF da carta: ${err.message}",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    fun buildEmailPayload(): CoordinatorSharePayload? {
        val snap = uiState.value
        val letter = snap.previewLetter ?: return null
        if (!letter.isValid) {
            formState.update { it.copy(statusMessage = letter.validationErrors.first(), isError = true) }
            return null
        }
        return CoordinatorSharePayload(
            recipientEmail = snap.profile.coordinatorEmail,
            subject = letter.emailSubject,
            body = letter.bodyText
        )
    }

    private fun parseHm(hoursStr: String, minutesStr: String): Int {
        val h = hoursStr.toIntOrNull() ?: 0
        val m = minutesStr.toIntOrNull() ?: 0
        return (h * 60 + m).coerceAtLeast(0)
    }
}
