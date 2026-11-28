package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.HolidayScope
import br.com.pontosync.domain.model.MonthBalanceSummary
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompensationAndCoordinatorUseCaseTest {

    private val fakeHolidays = listOf(
        Holiday("2026-11-15", "Proclamação da República", HolidayScope.NATIONAL),
        Holiday("2026-11-20", "Dia da Consciência Negra", HolidayScope.NATIONAL),
        Holiday("2026-11-28", "Fundação de Franca", HolidayScope.MUNICIPAL, "SP", "Franca")
    )

    private val fakeHolidayRepo = object : HolidayRepository {
        override fun observeHolidaysForYear(year: Int): Flow<List<Holiday>> = MutableStateFlow(fakeHolidays)
        override suspend fun syncHolidaysIfNeeded(
            year: Int,
            stateUf: String,
            cityName: String,
            forceRefresh: Boolean
        ): Result<List<Holiday>> = Result.success(fakeHolidays)

        override suspend fun getHolidayOnDate(isoDate: String): Holiday? =
            fakeHolidays.firstOrNull { it.date == isoDate }
    }

    private val savedRequests = mutableListOf<CompensationRequest>()
    private val fakeCompRepo = object : CompensationRepository {
        override fun observeCompensations(): Flow<List<CompensationRequest>> = MutableStateFlow(savedRequests)
        override suspend fun scheduleCompensation(request: CompensationRequest): Long {
            val withId = request.copy(id = (savedRequests.size + 1).toLong())
            savedRequests.add(withId)
            return withId.id
        }
        override suspend fun deleteCompensation(id: Long) {
            savedRequests.removeAll { it.id == id }
        }
    }

    private val scheduleUseCase = ScheduleCompensationUseCase(fakeHolidayRepo, fakeCompRepo)
    private val reportUseCase = GenerateCoordinatorReportUseCase()

    @Test
    fun `deve rejeitar agendamento em feriado municipal ou nacional`() = runTest {
        val result = scheduleUseCase(
            targetDate = "2026-11-20",
            requestedMinutes = 240,
            availableBalanceMinutes = 600,
            justification = "Compensação de banco de horas",
            coordinatorEmail = "coordenacao@exemplo.org"
        )
        assertTrue(result.isFailure)
        assertTrue(
            result.exceptionOrNull()?.message?.contains("feriado", ignoreCase = true) == true
        )
    }

    @Test
    fun `deve rejeitar agendamento em domingo DSR`() = runTest {
        // 2026-11-22 is a Sunday
        val result = scheduleUseCase(
            targetDate = "2026-11-22",
            requestedMinutes = 240,
            availableBalanceMinutes = 600,
            justification = "Compensação",
            coordinatorEmail = "coordenacao@exemplo.org"
        )
        assertTrue(result.isFailure)
        assertTrue(
            result.exceptionOrNull()?.message?.contains("domingo", ignoreCase = true) == true
        )
    }

    @Test
    fun `deve rejeitar agendamento quando saldo disponivel for insuficiente`() = runTest {
        val result = scheduleUseCase(
            targetDate = "2026-11-17",
            requestedMinutes = 300,
            availableBalanceMinutes = 180,
            justification = "Compensação",
            coordinatorEmail = "coordenacao@exemplo.org"
        )
        assertTrue(result.isFailure)
        assertTrue(
            result.exceptionOrNull()?.message?.contains("saldo", ignoreCase = true) == true
        )
    }

    @Test
    fun `deve aprovar agendamento em dia util com saldo suficiente e gerar relatorio formal`() = runTest {
        // 2026-11-17 is a Tuesday
        val scheduleResult = scheduleUseCase(
            targetDate = "2026-11-17",
            requestedMinutes = 240, // 04:00
            availableBalanceMinutes = 641, // +10:41
            justification = "Compensação referente às horas extras de Setembro/2026",
            coordinatorEmail = "coordenacao@exemplo.org"
        )
        assertTrue(scheduleResult.isSuccess)
        val saved = scheduleResult.getOrThrow()
        assertEquals(1L, saved.id)

        val balanceReport = OverallBalanceReport(
            months = listOf(
                MonthBalanceSummary(
                    referenceYearMonth = "2026-09",
                    scaleLabel = "P1383 (30h)",
                    normalMinutesV003 = 122 * 60 + 44,
                    overtimeCreditMinutesV154 = 10 * 60 + 48,
                    nightAdditionalMinutesV171 = 11 * 60 + 3,
                    delayDebitMinutesD036 = 7,
                    compensatedMinutesC502 = 0,
                    netBalanceMinutes = 641
                )
            ),
            totalNormalMinutesV003 = 122 * 60 + 44,
            totalCreditMinutesV154 = 648,
            totalNightMinutesV171 = 663,
            totalDelayMinutesD036 = 7,
            totalCompensatedMinutesC502 = 0,
            totalNetSheetMinutes = 641,
            plannedCompensationMinutes = 240,
            availableMinutesToSchedule = 401
        )

        val payload = reportUseCase(
            employeeName = "Colaborador Exemplo",
            role = "Monitor de Educacao Profissional - 30h",
            balanceReport = balanceReport,
            requests = listOf(saved),
            coordinatorEmail = "coordenacao@exemplo.org"
        )

        assertTrue(payload.subject.contains("Colaborador Exemplo"))
        assertTrue(payload.body.contains("V154"))
        assertTrue(payload.body.contains("D036"))
        assertTrue(payload.body.contains("C502"))
        assertTrue(payload.body.contains("17/11/2026"))
        assertTrue(payload.body.contains("04:00"))
        assertTrue(payload.body.contains("+06:41"))
    }

    @Test
    fun `deve estruturar email generico para qualquer usuario sem nome ou cargo fixos`() {
        val emptyReport = OverallBalanceReport(
            months = emptyList(),
            totalNormalMinutesV003 = 0,
            totalCreditMinutesV154 = 0,
            totalNightMinutesV171 = 0,
            totalDelayMinutesD036 = 0,
            totalCompensatedMinutesC502 = 0,
            totalNetSheetMinutes = 0,
            plannedCompensationMinutes = 0,
            availableMinutesToSchedule = 0
        )

        val genericPayload = reportUseCase(
            employeeName = "",
            role = "",
            balanceReport = emptyReport,
            requests = emptyList(),
            coordinatorEmail = "",
            recipientGreeting = "Gestão",
            additionalNote = "Fico à disposição."
        )
        assertEquals("Solicitação de Compensação de Horas", genericPayload.subject)
        assertTrue(genericPayload.body.contains("Olá, Gestão,"))
        assertTrue(genericPayload.body.contains("Observação: Fico à disposição."))
        assertTrue(genericPayload.body.contains("[Seu nome]"))
        assertTrue(!genericPayload.body.contains("()"))

        val namedOnlyPayload = reportUseCase(
            employeeName = "Maria Silva",
            role = "",
            balanceReport = emptyReport,
            requests = emptyList(),
            coordinatorEmail = "gestao@empresa.com"
        )
        assertEquals("Compensação de Horas - Maria Silva", namedOnlyPayload.subject)
        assertEquals("gestao@empresa.com", namedOnlyPayload.recipientEmail)
        assertTrue(namedOnlyPayload.body.contains("• Colaborador: Maria Silva\n"))
        assertTrue(!namedOnlyPayload.body.contains("()"))

        val justificationEmailUseCase = GenerateJustificationEmailUseCase()
        val justPayload = justificationEmailUseCase(
            employeeName = "Carlos Souza",
            employeeRole = "Analista",
            periodLabel = "01/11/2026 a 30/11/2026",
            justifiedCount = 5,
            recipientEmail = "rh@empresa.com"
        )
        assertEquals("rh@empresa.com", justPayload.recipientEmail)
        assertEquals("Justificativa de Ponto (01/11/2026 a 30/11/2026) - Carlos Souza", justPayload.subject)
        assertTrue(justPayload.body.contains("Carlos Souza (Analista)"))
        assertTrue(justPayload.body.contains("Ocorrências justificadas: 5"))
    }
}
