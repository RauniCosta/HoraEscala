package br.com.pontosync.ui

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.HolidayScope
import br.com.pontosync.domain.model.ScaleShiftPeriod
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.parser.EspelhoPontoTextParser
import br.com.pontosync.domain.parser.SampleEspelhoFixtures
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.TimeCardRepository
import br.com.pontosync.domain.usecase.CalculateHourBalanceUseCase
import br.com.pontosync.domain.usecase.GenerateCoordinatorReportUseCase
import br.com.pontosync.domain.usecase.ScheduleCompensationUseCase
import br.com.pontosync.ui.dashboard.DashboardViewModel
import br.com.pontosync.ui.importer.ImportViewModel
import br.com.pontosync.ui.schedule.ScheduleCompensationViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var sheetsFlow: MutableStateFlow<List<TimeCardSheet>>
    private lateinit var compensationsFlow: MutableStateFlow<List<CompensationRequest>>
    private lateinit var holidaysFlow: MutableStateFlow<List<Holiday>>

    private lateinit var fakeTimeCardRepo: TimeCardRepository
    private lateinit var fakeCompRepo: CompensationRepository
    private lateinit var fakeHolidayRepo: HolidayRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        sheetsFlow = MutableStateFlow(emptyList())
        compensationsFlow = MutableStateFlow(emptyList())
        holidaysFlow = MutableStateFlow(
            listOf(Holiday("2026-11-20", "Consciência Negra", HolidayScope.NATIONAL))
        )

        fakeTimeCardRepo = object : TimeCardRepository {
            override fun observeTimeCards(): Flow<List<TimeCardSheet>> = sheetsFlow
            override suspend fun saveTimeCard(sheet: TimeCardSheet) {
                val updated = sheetsFlow.value.filterNot { it.referenceYearMonth == sheet.referenceYearMonth } + sheet
                sheetsFlow.value = updated
            }
            override suspend fun deleteTimeCard(referenceYearMonth: String) {
                sheetsFlow.value = sheetsFlow.value.filterNot { it.referenceYearMonth == referenceYearMonth }
            }
            override suspend fun extractAndParsePdfBytes(bytes: ByteArray): Result<TimeCardSheet> {
                return EspelhoPontoTextParser().parse(bytes.decodeToString())
            }
        }

        fakeCompRepo = object : CompensationRepository {
            override fun observeCompensations(): Flow<List<CompensationRequest>> = compensationsFlow
            override suspend fun scheduleCompensation(request: CompensationRequest): Long {
                val newId = (compensationsFlow.value.size + 1).toLong()
                val withId = request.copy(id = newId)
                compensationsFlow.value = compensationsFlow.value + withId
                return newId
            }
            override suspend fun deleteCompensation(id: Long) {
                compensationsFlow.value = compensationsFlow.value.filterNot { it.id == id }
            }
        }

        fakeHolidayRepo = object : HolidayRepository {
            override fun observeHolidaysForYear(year: Int): Flow<List<Holiday>> = holidaysFlow
            override suspend fun syncHolidaysIfNeeded(
                year: Int,
                stateUf: String,
                cityName: String,
                forceRefresh: Boolean
            ): Result<List<Holiday>> = Result.success(holidaysFlow.value)

            override suspend fun getHolidayOnDate(isoDate: String): Holiday? =
                holidaysFlow.value.firstOrNull { it.date == isoDate }
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `ImportViewModel deve importar todas as 5 competencias reais e popular DashboardViewModel`() = runTest {
        val importVm = ImportViewModel(fakeTimeCardRepo)
        val dashboardVm = DashboardViewModel(
            timeCardRepository = fakeTimeCardRepo,
            compensationRepository = fakeCompRepo,
            calculateHourBalanceUseCase = CalculateHourBalanceUseCase()
        )

        val collectImportJob = backgroundScope.launch(testDispatcher) {
            importVm.uiState.collect()
        }
        val collectDashboardJob = backgroundScope.launch(testDispatcher) {
            dashboardVm.uiState.collect()
        }

        importVm.importAllFiveSamples()
        assertFalse(importVm.uiState.value.isError)
        assertEquals(5, importVm.uiState.value.importedSheets.size)
        assertEquals(5, dashboardVm.uiState.value.sheets.size)
        assertEquals("+48:12", dashboardVm.uiState.value.balanceReport.formattedAvailableBalance)

        collectImportJob.cancel()
        collectDashboardJob.cancel()
    }

    @Test
    fun `ScheduleCompensationViewModel deve agendar multiplas datas respeitando a escala fixa de cada dia da semana`() = runTest {
        val importVm = ImportViewModel(fakeTimeCardRepo)
        val collectImportJob = backgroundScope.launch(testDispatcher) {
            importVm.uiState.collect()
        }
        importVm.importAllFiveSamples()

        val calcUseCase = CalculateHourBalanceUseCase()
        val scheduleUseCase = ScheduleCompensationUseCase(fakeHolidayRepo, fakeCompRepo)
        val reportUseCase = GenerateCoordinatorReportUseCase()

        val scheduleVm = ScheduleCompensationViewModel(
            timeCardRepository = fakeTimeCardRepo,
            holidayRepository = fakeHolidayRepo,
            compensationRepository = fakeCompRepo,
            calculateHourBalanceUseCase = calcUseCase,
            scheduleCompensationUseCase = scheduleUseCase,
            generateCoordinatorReportUseCase = reportUseCase
        )

        val collectJob = backgroundScope.launch(testDispatcher) {
            scheduleVm.uiState.collect()
        }

        // "2026-11-17" (Terça: 07:56 = 476m) já vem pré-selecionado;
        // Adicionamos Quarta (03:56 = 236m), Quinta (04:00 = 240m) e Sexta (05:56 = 356m)
        scheduleVm.toggleCalendarDate("2026-11-18")
        scheduleVm.toggleCalendarDate("2026-11-19")
        scheduleVm.toggleCalendarDate("2026-11-27")
        scheduleVm.submitCompensationRequest()

        assertFalse(scheduleVm.uiState.value.isError)
        val scheduled = scheduleVm.uiState.value.scheduledCompensations
        assertEquals(4, scheduled.size)
        assertEquals(476, scheduled[0].requestedMinutes) // Terça: 07:56
        assertEquals(236, scheduled[1].requestedMinutes) // Quarta: 03:56
        assertEquals(240, scheduled[2].requestedMinutes) // Quinta: 04:00
        assertEquals(356, scheduled[3].requestedMinutes) // Sexta: 05:56

        val payload = scheduleVm.uiState.value.sharePayload
        assertNotNull(payload)
        assertTrue(payload!!.body.contains("Carga total compensada: 21:48"))
        assertTrue(payload.body.contains("17/11/2026 — Carga: 07:56"))
        assertTrue(payload.body.contains("18/11/2026 — Carga: 03:56"))
        assertTrue(payload.body.contains("19/11/2026 — Carga: 04:00"))
        assertTrue(payload.body.contains("27/11/2026 — Carga: 05:56"))

        collectImportJob.cancel()
        collectJob.cancel()
    }
}
