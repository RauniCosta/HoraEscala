package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.CompensationStatus
import br.com.pontosync.domain.model.EmployeeInfo
import br.com.pontosync.domain.model.PayrollVerba
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.VerbaCode
import br.com.pontosync.domain.model.WorkScheduleEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class CalculateHourBalanceUseCaseTest {

    private val useCase = CalculateHourBalanceUseCase()

    @Test
    fun `deve calcular saldo liquido mensal V154 menos D036 menos C502 para os 5 meses reais`() {
        val sheets = listOf(
            sheet(
                yearMonth = "2026-05",
                scaleCode = "P0032",
                v003 = 31 to 35,
                v154 = 4 to 41,
                v171 = 4 to 4
            ),
            sheet(
                yearMonth = "2026-06",
                scaleCode = "P0032",
                v003 = 49 to 17,
                v154 = 14 to 21,
                v171 = 7 to 11,
                d036 = 4 to 1,
                c502 = 3 to 55
            ),
            sheet(
                yearMonth = "2026-07",
                scaleCode = "P0032",
                v003 = 42 to 35,
                v154 = 43 to 36,
                v171 = 10 to 13,
                d036 = 16 to 39,
                c502 = 11 to 47
            ),
            sheet(
                yearMonth = "2026-08",
                scaleCode = "P0032",
                v003 = 51 to 2,
                v154 = 23 to 23,
                v171 = 5 to 49,
                d036 = 12 to 8
            ),
            sheet(
                yearMonth = "2026-09",
                scaleCode = "P1383",
                v003 = 122 to 44,
                v154 = 10 to 48,
                v171 = 11 to 3,
                d036 = 0 to 7
            )
        )

        val report = useCase(sheets = sheets, compensations = emptyList())

        assertEquals(5, report.months.size)

        // Maio/2026: +04:41 (281 min)
        assertEquals(281, report.months[0].netBalanceMinutes)
        assertEquals("+04:41", report.months[0].formattedNetBalance)

        // Junho/2026: 14:21 (861) - 04:01 (241) - 03:55 (235) = +06:25 (385 min)
        assertEquals(385, report.months[1].netBalanceMinutes)
        assertEquals("+06:25", report.months[1].formattedNetBalance)

        // Julho/2026: 43:36 (2616) - 16:39 (999) - 11:47 (707) = +15:10 (910 min)
        assertEquals(910, report.months[2].netBalanceMinutes)
        assertEquals("+15:10", report.months[2].formattedNetBalance)

        // Agosto/2026: 23:23 (1403) - 12:08 (728) = +11:15 (675 min)
        assertEquals(675, report.months[3].netBalanceMinutes)
        assertEquals("+11:15", report.months[3].formattedNetBalance)

        // Setembro/2026: 10:48 (648) - 00:07 (7) = +10:41 (641 min)
        assertEquals(641, report.months[4].netBalanceMinutes)
        assertEquals("+10:41", report.months[4].formattedNetBalance)

        // Total líquido acumulado: 281 + 385 + 910 + 675 + 641 = 2892 min (+48:12)
        assertEquals(2892, report.totalNetSheetMinutes)
        assertEquals("+48:12", report.formattedNetSheetBalance)
        assertEquals(2892, report.availableMinutesToSchedule)
    }

    @Test
    fun `deve deduzir agendamentos PENDING e APPROVED mas ignorar APPLIED_IN_TIMECARD`() {
        val sheets = listOf(
            sheet(
                yearMonth = "2026-09",
                scaleCode = "P1383",
                v003 = 122 to 44,
                v154 = 10 to 48,
                v171 = 11 to 3,
                d036 = 0 to 7
            )
        )
        val compensations = listOf(
            CompensationRequest(
                id = 1L,
                targetDate = "2026-11-16",
                requestedMinutes = 240, // 04:00
                justification = "Compensação turno tarde",
                status = CompensationStatus.PENDING
            ),
            CompensationRequest(
                id = 2L,
                targetDate = "2026-11-17",
                requestedMinutes = 120, // 02:00
                justification = "Saída antecipada",
                status = CompensationStatus.APPROVED
            ),
            CompensationRequest(
                id = 3L,
                targetDate = "2026-07-10",
                requestedMinutes = 300,
                justification = "Já lançada em C502",
                status = CompensationStatus.APPLIED_IN_TIMECARD
            )
        )

        val report = useCase(sheets, compensations)
        assertEquals(641, report.totalNetSheetMinutes)
        assertEquals(360, report.plannedCompensationMinutes)
        assertEquals(281, report.availableMinutesToSchedule)
        assertEquals("+04:41", report.formattedAvailableBalance)
    }

    private fun sheet(
        yearMonth: String,
        scaleCode: String,
        v003: Pair<Int, Int>,
        v154: Pair<Int, Int>,
        v171: Pair<Int, Int>,
        d036: Pair<Int, Int>? = null,
        c502: Pair<Int, Int>? = null
    ): TimeCardSheet {
        val verbas = buildList {
            add(PayrollVerba("V003", VerbaCode.V003, "Salario", v003.first, v003.second))
            add(PayrollVerba("V154", VerbaCode.V154, "Hora Extra 100%", v154.first, v154.second))
            add(PayrollVerba("V171", VerbaCode.V171, "Adicional Noturno", v171.first, v171.second))
            if (d036 != null) {
                add(PayrollVerba("D036", VerbaCode.D036, "Atrasos", d036.first, d036.second))
            }
            if (c502 != null) {
                add(PayrollVerba("C502", VerbaCode.C502, "Compensacao", c502.first, c502.second))
            }
        }
        return TimeCardSheet(
            referenceYearMonth = yearMonth,
            employee = EmployeeInfo(
                employerName = "Instituicao Exemplo",
                cnpj = "00.000.000/0001-00",
                employeeName = "Colaborador Exemplo",
                role = "Monitor de Educacao Profissional",
                weeklyContractHours = 30,
                admissionDate = "19/05/2026",
                cpf = "000.000.000-00",
                department = "Tecnologia",
                location = "UNIDADE-01"
            ),
            schedules = listOf(
                WorkScheduleEntry(
                    scaleCode = scaleCode,
                    scaleName = "Escala $scaleCode",
                    turn = 1,
                    startDate = "01/09/2026",
                    endDate = null,
                    scheduleId = "17813",
                    entryTime = "18:30",
                    intervalStart = null,
                    intervalReturn = null,
                    exitTime = "22:26",
                    mandatoryInterval = true
                )
            ),
            dailyPunches = emptyList(),
            verbas = verbas
        )
    }
}
