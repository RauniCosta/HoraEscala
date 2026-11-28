package br.com.pontosync.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.pontosync.data.local.InMemoryUserProfileRepository
import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.CompensationStatus
import br.com.pontosync.domain.model.DailyScaleShift
import br.com.pontosync.domain.model.FixedScaleWeekdayResolver
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.model.ScaleShiftPeriod
import br.com.pontosync.domain.model.UserEmailProfile
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.TimeCardRepository
import br.com.pontosync.domain.repository.UserProfileRepository
import br.com.pontosync.domain.usecase.CalculateHourBalanceUseCase
import br.com.pontosync.domain.usecase.CoordinatorSharePayload
import br.com.pontosync.domain.usecase.GenerateCoordinatorReportUseCase
import br.com.pontosync.domain.usecase.ScheduleCompensationUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

data class ScheduleUiState(
    val displayedYearMonth: String = "2026-11",
    val selectedDates: Set<String> = setOf("2026-11-17"),
    val selectedShiftPeriod: ScaleShiftPeriod = ScaleShiftPeriod.INTEGRAL,
    val targetDate: String = "2026-11-17",
    val hoursInput: String = "07",
    val minutesInput: String = "56",
    val justification: String = "Escala P1383 - Terça-feira (13:30 às 17:30 / 18:30 às 22:26)",
    val employeeName: String = "",
    val employeeRole: String = "",
    val coordinatorEmail: String = "",
    val recipientGreeting: String = UserEmailProfile.DEFAULT_RECIPIENT_GREETING,
    val additionalNote: String = "",
    val activeScaleCode: String = "P1383",
    val activeScaleLabel: String = "Escala P1383 (30h)",
    val selectedDayShifts: List<Pair<String, DailyScaleShift>> = emptyList(),
    val holidays: List<Holiday> = emptyList(),
    val scheduledCompensations: List<CompensationRequest> = emptyList(),
    val balanceReport: OverallBalanceReport? = null,
    val sharePayload: CoordinatorSharePayload? = null,
    val feedbackMessage: String? = null,
    val isError: Boolean = false,
    val isSyncingHolidays: Boolean = false
) {
    val totalSelectedMinutes: Int
        get() = if (selectedDayShifts.isNotEmpty()) {
            selectedDayShifts.sumOf { (_, shift) -> shift.workloadMinutes }
        } else {
            selectedDates.sumOf { date ->
                FixedScaleWeekdayResolver.resolveForDate(date, activeScaleCode).workloadMinutes
            }
        }
}

class ScheduleCompensationViewModel(
    timeCardRepository: TimeCardRepository,
    private val holidayRepository: HolidayRepository,
    private val compensationRepository: CompensationRepository,
    private val calculateHourBalanceUseCase: CalculateHourBalanceUseCase,
    private val scheduleCompensationUseCase: ScheduleCompensationUseCase,
    private val generateCoordinatorReportUseCase: GenerateCoordinatorReportUseCase,
    private val userProfileRepository: UserProfileRepository = InMemoryUserProfileRepository()
) : ViewModel() {

    private val formState = MutableStateFlow(ScheduleUiState())
    private val customNameEdited = MutableStateFlow(false)
    private val customRoleEdited = MutableStateFlow(false)

    val uiState: StateFlow<ScheduleUiState> = combine(
        formState,
        timeCardRepository.observeTimeCards(),
        holidayRepository.observeHolidaysForYear(2026),
        compensationRepository.observeCompensations(),
        userProfileRepository.observeProfile()
    ) { form, sheets, holidays, compensations, profile ->
        val balance = calculateHourBalanceUseCase(sheets, compensations)
        val latestSheet = sheets.maxByOrNull { it.referenceYearMonth }
        val latestEmployee = latestSheet?.employee
        val resolvedName = resolveField(
            typed = form.employeeName,
            wasEdited = customNameEdited.value,
            saved = profile.employeeName,
            fromSheet = latestEmployee?.employeeName.orEmpty()
        )
        val resolvedRole = resolveField(
            typed = form.employeeRole,
            wasEdited = customRoleEdited.value,
            saved = profile.employeeRole,
            fromSheet = latestEmployee?.role.orEmpty()
        )
        val resolvedEmail = form.coordinatorEmail.ifBlank { profile.coordinatorEmail }
        val resolvedGreeting = form.recipientGreeting.ifBlank { profile.recipientGreeting }
        val scaleCode = latestSheet?.schedules?.firstOrNull()?.scaleCode ?: "P1383"
        val scaleHours = latestEmployee?.weeklyContractHours ?: 30

        val dayShifts = form.selectedDates.sorted().map { date ->
            date to FixedScaleWeekdayResolver.resolveForDate(date, scaleCode)
        }

        val previewRequests = if (compensations.isNotEmpty()) {
            compensations
        } else {
            dayShifts.map { (date, shift) ->
                CompensationRequest(
                    targetDate = date,
                    requestedMinutes = shift.workloadMinutes,
                    justification = "Escala $scaleCode - ${shift.scheduleDescription}",
                    coordinatorEmail = resolvedEmail,
                    status = CompensationStatus.PENDING
                )
            }
        }

        val reportPayload = generateCoordinatorReportUseCase(
            employeeName = resolvedName,
            role = resolvedRole,
            balanceReport = balance,
            requests = previewRequests,
            coordinatorEmail = resolvedEmail,
            recipientGreeting = resolvedGreeting,
            additionalNote = form.additionalNote
        )

        form.copy(
            employeeName = resolvedName,
            employeeRole = resolvedRole,
            coordinatorEmail = resolvedEmail,
            recipientGreeting = resolvedGreeting,
            activeScaleCode = scaleCode,
            activeScaleLabel = "Escala $scaleCode (${scaleHours}h)",
            selectedDayShifts = dayShifts,
            holidays = holidays,
            scheduledCompensations = compensations.sortedBy { it.targetDate },
            balanceReport = balance,
            sharePayload = reportPayload
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScheduleUiState()
    )

    init {
        syncHolidays(force = false)
    }

    private fun resolveField(
        typed: String,
        wasEdited: Boolean,
        saved: String,
        fromSheet: String
    ): String {
        if (wasEdited) return typed
        if (saved.isNotBlank()) return saved
        return fromSheet
    }

    fun changeCalendarMonth(offsetMonths: Long) {
        formState.update { state ->
            val currentYm = runCatching { YearMonth.parse(state.displayedYearMonth) }
                .getOrDefault(YearMonth.of(2026, 11))
            val nextYm = currentYm.plusMonths(offsetMonths)
            state.copy(displayedYearMonth = nextYm.toString(), feedbackMessage = null, isError = false)
        }
    }

    fun toggleCalendarDate(isoDate: String) {
        formState.update { state ->
            val updated = if (state.selectedDates.contains(isoDate)) {
                state.selectedDates - isoDate
            } else {
                state.selectedDates + isoDate
            }
            val primaryDate = updated.sorted().firstOrNull() ?: isoDate
            state.copy(
                selectedDates = updated,
                targetDate = primaryDate,
                feedbackMessage = null,
                isError = false
            )
        }
    }

    fun selectShiftPeriod(period: ScaleShiftPeriod) {
        val h = "%02d".format(period.minutes / 60)
        val m = "%02d".format(period.minutes % 60)
        formState.update {
            it.copy(
                selectedShiftPeriod = period,
                hoursInput = h,
                minutesInput = m,
                justification = "Período ${period.title}: ${period.scheduleRange}",
                feedbackMessage = null,
                isError = false
            )
        }
    }

    fun updateTargetDate(date: String) {
        formState.update {
            it.copy(
                targetDate = date,
                selectedDates = setOf(date),
                feedbackMessage = null,
                isError = false
            )
        }
    }

    fun updateDuration(hours: String, minutes: String) {
        formState.update {
            it.copy(
                hoursInput = hours.filter { ch -> ch.isDigit() }.take(2),
                minutesInput = minutes.filter { ch -> ch.isDigit() }.take(2),
                feedbackMessage = null,
                isError = false
            )
        }
    }

    fun updateJustification(value: String) {
        formState.update { it.copy(justification = value, feedbackMessage = null, isError = false) }
    }

    fun updateEmployeeName(value: String) {
        customNameEdited.value = true
        formState.update { it.copy(employeeName = value, feedbackMessage = null, isError = false) }
        persistProfileAsync()
    }

    fun updateEmployeeRole(value: String) {
        customRoleEdited.value = true
        formState.update { it.copy(employeeRole = value, feedbackMessage = null, isError = false) }
        persistProfileAsync()
    }

    fun updateCoordinatorEmail(value: String) {
        formState.update { it.copy(coordinatorEmail = value, feedbackMessage = null, isError = false) }
        persistProfileAsync()
    }

    fun updateRecipientGreeting(value: String) {
        formState.update { it.copy(recipientGreeting = value, feedbackMessage = null, isError = false) }
        persistProfileAsync()
    }

    fun updateAdditionalNote(value: String) {
        formState.update { it.copy(additionalNote = value, feedbackMessage = null, isError = false) }
    }

    private fun persistProfileAsync() {
        val snap = uiState.value
        val form = formState.value
        viewModelScope.launch {
            val current = userProfileRepository.observeProfile().first()
            userProfileRepository.saveProfile(
                current.copy(
                    employeeName = if (customNameEdited.value) form.employeeName else snap.employeeName,
                    employeeRole = if (customRoleEdited.value) form.employeeRole else snap.employeeRole,
                    coordinatorEmail = form.coordinatorEmail.ifBlank { snap.coordinatorEmail },
                    recipientGreeting = form.recipientGreeting.ifBlank { snap.recipientGreeting }
                )
            )
        }
    }

    fun syncHolidays(force: Boolean = true) {
        viewModelScope.launch {
            formState.update { it.copy(isSyncingHolidays = true) }
            holidayRepository.syncHolidaysIfNeeded(
                year = 2026,
                stateUf = "SP",
                cityName = "Franca",
                forceRefresh = force
            ).fold(
                onSuccess = { list ->
                    formState.update {
                        it.copy(
                            isSyncingHolidays = false,
                            feedbackMessage = if (force) "${list.size} feriados atualizados." else it.feedbackMessage,
                            isError = false
                        )
                    }
                },
                onFailure = { err ->
                    formState.update {
                        it.copy(
                            isSyncingHolidays = false,
                            feedbackMessage = "Falha ao sincronizar feriados: ${err.message}",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    fun submitCompensationRequest() {
        val snapshot = uiState.value
        val scaleCode = snapshot.activeScaleCode
        val datesToSchedule = snapshot.selectedDates.sorted().ifEmpty { listOf(snapshot.targetDate) }

        viewModelScope.launch {
            var remainingAvailable = snapshot.balanceReport?.availableMinutesToSchedule ?: 0
            var scheduledCount = 0
            var firstError: String? = null

            for (dateStr in datesToSchedule) {
                val dayShift = FixedScaleWeekdayResolver.resolveForDate(dateStr, scaleCode)
                val dayMinutes = dayShift.workloadMinutes
                val dayJustification = "Escala $scaleCode - ${dayShift.scheduleDescription}"

                val res = scheduleCompensationUseCase(
                    targetDate = dateStr,
                    requestedMinutes = dayMinutes,
                    availableBalanceMinutes = remainingAvailable,
                    justification = dayJustification,
                    coordinatorEmail = snapshot.coordinatorEmail
                )
                res.fold(
                    onSuccess = {
                        remainingAvailable -= dayMinutes
                        scheduledCount++
                    },
                    onFailure = { err ->
                        if (firstError == null) {
                            firstError = err.message
                        }
                    }
                )
            }

            if (firstError != null && scheduledCount == 0) {
                formState.update {
                    it.copy(
                        feedbackMessage = firstError ?: "Não foi possível agendar.",
                        isError = true
                    )
                }
            } else {
                formState.update {
                    it.copy(
                        feedbackMessage = "$scheduledCount dia(s) agendado(s) conforme a escala $scaleCode!",
                        isError = false
                    )
                }
            }
        }
    }

    fun deleteCompensation(id: Long) {
        viewModelScope.launch {
            compensationRepository.deleteCompensation(id)
        }
    }
}
