package br.com.pontosync.domain.integration

import br.com.pontosync.data.local.InMemoryPunchReminderConfigRepository
import br.com.pontosync.data.pdf.JustificationPdfService
import br.com.pontosync.data.pdf.PdfDocumentTypeDetector
import br.com.pontosync.data.repository.InMemoryPreJustificationRepository
import br.com.pontosync.data.repository.InMemoryPunchReceiptRepository
import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.CreditCompensationMode
import br.com.pontosync.domain.model.DebitCompensationMode
import br.com.pontosync.domain.model.DebitIncidentItem
import br.com.pontosync.domain.model.DebitShiftDirection
import br.com.pontosync.domain.model.DetectedPdfDocumentType
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationFortnight
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.OfficialLetterRequest
import br.com.pontosync.domain.model.OfficialLetterType
import br.com.pontosync.domain.model.PartialDayDirection
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.parser.EspelhoPontoTextParser
import br.com.pontosync.domain.parser.SampleEspelhoFixtures
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.TimeCardRepository
import br.com.pontosync.domain.usecase.BuildPreJustificationsAndForecastUseCase
import br.com.pontosync.domain.usecase.CalculateHourBalanceUseCase
import br.com.pontosync.domain.usecase.GenerateOfficialLetterUseCase
import br.com.pontosync.ui.dashboard.DashboardViewModel
import br.com.pontosync.ui.justification.JustificationViewModel
import br.com.pontosync.ui.punch.PunchTrackerViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class IntegratedFlowAndLettersTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val letterGenerator = GenerateOfficialLetterUseCase()
    private val forecastUseCase = BuildPreJustificationsAndForecastUseCase()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `deve detectar desvios nas marcacoes, salvar pre-justificativa e preencher automaticamente o PDF RVE0202R`() = runTest {
        val receiptsRepo = InMemoryPunchReceiptRepository(
            listOf(
                // 04/11/2026 QUA (escala 18:30-22:26 = 3h56): trabalhou 18:03-22:38 = 4h35 -> +0:39 Crédito
                PunchReceipt(nsr = "901", isoDate = "2026-11-04", time = "18:03"),
                PunchReceipt(nsr = "902", isoDate = "2026-11-04", time = "22:38"),
                // 19/11/2026 QUI (escala 13:30-17:30 = 4h00): apenas 17:55 -> Ímpar
                PunchReceipt(nsr = "903", isoDate = "2026-11-19", time = "17:55")
            )
        )
        val preJustRepo = InMemoryPreJustificationRepository()
        val configRepo = InMemoryPunchReminderConfigRepository(PunchReminderConfig(scaleCode = "P1383"))

        val punchVm = PunchTrackerViewModel(
            receiptRepository = receiptsRepo,
            configRepository = configRepo,
            holidayRepository = EmptyHolidayRepo(),
            compensationRepository = EmptyCompRepo(),
            preJustificationRepository = preJustRepo,
            nowProvider = { LocalDateTime.of(2026, 11, 20, 10, 0) }
        )

        // Verifica que os desvios foram detectados automaticamente a partir das marcações
        val deviations = punchVm.uiState.value.monthDeviations
        assertTrue(deviations.any { it.isoDate == "2026-11-04" && it.detectedType == JustificationType.CREDITO })
        assertTrue(deviations.any { it.isoDate == "2026-11-19" && it.detectedType == JustificationType.IMPAR })

        // Usuário prepara as justificativas no dia em que ocorreram
        punchVm.savePreJustification(
            isoDate = "2026-11-04",
            expectedType = JustificationType.CREDITO,
            reason = "Atendimento estendido turma noite"
        )
        punchVm.savePreJustification(
            isoDate = "2026-11-19",
            expectedType = JustificationType.IMPAR,
            reason = "Esquecimento de entrada",
            missingPunchTime = "1330",
            balanceReason = "Demanda extra laboratório"
        )

        // Dias depois o RH envia o PDF RVE0202R
        val rhPdfText = listOf(
            """
            Unidade: SENAC FRANCA
            Depto.: FRA - REDES
            ID: 12345 Nome: COLABORADOR EXEMPLO Cargo: MONITOR - 30H
            Período: 01/11/2026 a 30/11/2026
            04/11/26 QUA 18:03 22:38 0:39 Crédito
            19/11/26 QUI 17:55 -4:00 Ímpar
            Total -3:21
            QUI 13:30 17:30
            """.trimIndent()
        )
        val fakeJustPdfService = object : JustificationPdfService {
            override suspend fun extractPagesText(pdfBytes: ByteArray) = Result.success(rhPdfText)
            override suspend fun generateFilledPdf(
                originalPdfBytes: ByteArray,
                document: JustificationDocument,
                fillDate: LocalDate,
                fortnight: JustificationFortnight,
                firstFortnightCutoff: LocalDate?
            ) = Result.success("PDF_OK".toByteArray())
        }

        val justVm = JustificationViewModel(
            pdfService = fakeJustPdfService,
            preJustificationRepository = preJustRepo,
            punchReceiptRepository = receiptsRepo,
            reminderConfigRepository = configRepo,
            initialFillDate = LocalDate.of(2026, 11, 28)
        )
        justVm.importJustificationPdf("PDF".toByteArray())

        // Deve ter pré-preenchido automaticamente as 2 linhas e já ficar pronto para exportar!
        assertEquals(2, justVm.uiState.value.preFilledFromDraftsCount)
        assertTrue(justVm.uiState.value.validation.isReadyToExport)
        assertEquals(2, justVm.uiState.value.validation.completedCount)
        val row19 = justVm.uiState.value.document!!.rows.first { it.isoDate == "2026-11-19" }
        assertEquals("Esquecimento de entrada", row19.reason)
        assertEquals("13:30", row19.missingPunches[1])
        assertEquals("Demanda extra laboratório", row19.balanceReason)
    }

    @Test
    fun `Banco deve somar previsao de mes aberto e homologar automaticamente ao importar Espelho de Ponto`() = runTest {
        val sheetsFlow = MutableStateFlow<List<TimeCardSheet>>(emptyList())
        val timeCardRepo = object : TimeCardRepository {
            override fun observeTimeCards(): Flow<List<TimeCardSheet>> = sheetsFlow
            override suspend fun saveTimeCard(sheet: TimeCardSheet) {
                sheetsFlow.value = sheetsFlow.value.filterNot { it.referenceYearMonth == sheet.referenceYearMonth } + sheet
            }
            override suspend fun deleteTimeCard(referenceYearMonth: String) {
                sheetsFlow.value = sheetsFlow.value.filterNot { it.referenceYearMonth == referenceYearMonth }
            }
            override suspend fun extractAndParsePdfBytes(bytes: ByteArray) =
                EspelhoPontoTextParser().parse(bytes.decodeToString())
        }

        // Comprovantes coletados em Setembro/2026 (09/09 QUA 18:00-22:36 = +0:40 crédito) antes do Espelho
        val receiptsRepo = InMemoryPunchReceiptRepository(
            listOf(
                PunchReceipt(nsr = "801", isoDate = "2026-09-09", time = "18:00"),
                PunchReceipt(nsr = "802", isoDate = "2026-09-09", time = "22:36")
            )
        )

        val dashboardVm = DashboardViewModel(
            timeCardRepository = timeCardRepo,
            compensationRepository = EmptyCompRepo(),
            calculateHourBalanceUseCase = CalculateHourBalanceUseCase(),
            punchReceiptRepository = receiptsRepo,
            reminderConfigRepository = InMemoryPunchReminderConfigRepository(PunchReminderConfig(scaleCode = "P1383"))
        )

        val collectJob = backgroundScope.launch(testDispatcher) { dashboardVm.uiState.collect() }

        // Antes de importar o espelho de 2026-09: aparece como previsão em aberto (+40 min)
        assertEquals(1, dashboardVm.uiState.value.openForecastMonths.size)
        assertEquals(40, dashboardVm.uiState.value.openForecastNetMinutes)
        assertEquals(40, dashboardVm.uiState.value.projectedAvailableMinutes)

        // Ao importar o Espelho oficial de 2026-09: mês sai de previsão e passa a homologado (sem dupla contagem)
        val sepSheet = EspelhoPontoTextParser().parse(SampleEspelhoFixtures.SETEMBRO_2026).getOrThrow()
        timeCardRepo.saveTimeCard(sepSheet)

        assertEquals(0, dashboardVm.uiState.value.openForecastMonths.size)
        assertEquals(0, dashboardVm.uiState.value.openForecastNetMinutes)
        assertTrue(dashboardVm.uiState.value.homologationComparisons.containsKey("2026-09"))
        assertEquals(
            dashboardVm.uiState.value.balanceReport.availableMinutesToSchedule,
            dashboardVm.uiState.value.projectedAvailableMinutes
        )

        collectJob.cancel()
    }

    @Test
    fun `GenerateOfficialLetterUseCase deve gerar fielmente os 3 modelos de carta com validacoes obrigatorias`() {
        val issueDate = LocalDate.of(2026, 12, 12)

        // Modelo 1 — Crédito (Parte do dia)
        val creditLetter = letterGenerator(
            OfficialLetterRequest(
                type = OfficialLetterType.CREDIT_COMPENSATION,
                issueDate = issueDate,
                city = "Franca",
                unitDepartment = "Senac Franca",
                employeeName = "Colaborador Exemplo",
                employeeId = "12345",
                creditMode = CreditCompensationMode.PARTIAL_DAY,
                periodStartIso = "2026-12-14",
                periodEndIso = "2026-12-18",
                partialDailyMinutes = 60,
                partialDirection = PartialDayDirection.LEAVE_EARLIER,
                totalMinutes = 300
            )
        )
        assertTrue(creditLetter.isValid)
        assertTrue(creditLetter.bodyText.contains("Franca, 12 de dezembro de 2026"))
        assertTrue(creditLetter.bodyText.contains("Sr.(a) Gerente Senac Franca"))
        assertTrue(creditLetter.bodyText.contains("Colaborador Exemplo (ID 12345)"))
        assertTrue(creditLetter.bodyText.contains("Sairei mais cedo 01:00 hora(s)"))
        assertTrue(creditLetter.bodyText.contains("05:00 hora(s)"))

        // Modelo 2 — Débito exige confirmação de não utilizar intervalo de refeição
        val debitWithoutConfirm = letterGenerator(
            OfficialLetterRequest(
                type = OfficialLetterType.DEBIT_COMPENSATION,
                issueDate = issueDate,
                debitMode = DebitCompensationMode.DATE_PERIOD,
                periodStartIso = "2026-12-14",
                periodEndIso = "2026-12-18",
                debitDailyMinutes = 60,
                debitDirection = DebitShiftDirection.LEAVE_LATER,
                totalMinutes = 300,
                confirmedNoMealBreakCompensation = false
            )
        )
        assertFalse(debitWithoutConfirm.isValid)
        assertTrue(debitWithoutConfirm.validationErrors.any { it.contains("intervalo") })

        val debitConfirmed = letterGenerator(
            OfficialLetterRequest(
                type = OfficialLetterType.DEBIT_COMPENSATION,
                issueDate = issueDate,
                city = "Franca",
                unitDepartment = "Senac Franca",
                employeeName = "Colaborador Exemplo",
                employeeId = "12345",
                debitMode = DebitCompensationMode.DATE_PERIOD,
                periodStartIso = "2026-12-14",
                periodEndIso = "2026-12-18",
                debitDailyMinutes = 60,
                debitDirection = DebitShiftDirection.LEAVE_LATER,
                totalMinutes = 300,
                confirmedNoMealBreakCompensation = true
            )
        )
        assertTrue(debitConfirmed.isValid)
        assertTrue(debitConfirmed.bodyText.contains("possuo a débito"))
        assertTrue(debitConfirmed.bodyText.contains("intervalo para descanso e refeição"))

        // Modelo 3 — Faltas/Atrasos > 15 min com saldo insuficiente exige período de compensação
        val incidents = listOf(
            DebitIncidentItem("2026-11-27", 356, "falta", selected = true),
            DebitIncidentItem("2026-11-05", 25, "atraso", selected = true)
        )
        val model3InsufficientNoPlan = letterGenerator(
            OfficialLetterRequest(
                type = OfficialLetterType.DEBIT_ABSENCES_DELAYS,
                issueDate = issueDate,
                incidents = incidents,
                availableCreditMinutes = 60, // menor que 381 min
                fallbackCompensationPeriod = ""
            )
        )
        assertTrue(model3InsufficientNoPlan.requiresCompensationPeriodInModel3)
        assertFalse(model3InsufficientNoPlan.isValid)

        val model3WithPlan = letterGenerator(
            OfficialLetterRequest(
                type = OfficialLetterType.DEBIT_ABSENCES_DELAYS,
                issueDate = issueDate,
                city = "Franca",
                unitDepartment = "Senac Franca",
                employeeName = "Colaborador Exemplo",
                employeeId = "12345",
                incidents = incidents,
                availableCreditMinutes = 60,
                fallbackCompensationPeriod = "15/12/2026 até 22/12/2026"
            )
        )
        assertTrue(model3WithPlan.isValid)
        assertTrue(model3WithPlan.bodyText.contains("27/11/2026  05:56 horas - falta"))
        assertTrue(model3WithPlan.bodyText.contains("05/11/2026  25 minutos - atraso"))
        assertTrue(model3WithPlan.bodyText.contains("15/12/2026 até 22/12/2026"))
    }

    @Test
    fun `PdfDocumentTypeDetector deve classificar automaticamente os 3 tipos de PDF do fluxo`() {
        assertEquals(
            DetectedPdfDocumentType.PUNCH_RECEIPTS,
            PdfDocumentTypeDetector.detectFromText("COMPROVANTE DE REGISTRO DE PONTO DO TRABALHADOR NSR: 963292011 INPI: 902201450")
        )
        assertEquals(
            DetectedPdfDocumentType.JUSTIFICATION_REPORT,
            PdfDocumentTypeDetector.detectFromText("RVE0202R Justificativa de Ponto 04/11/26 QUA 18:03 22:38 0:39 Crédito")
        )
        assertEquals(
            DetectedPdfDocumentType.ESPELHO_PONTO,
            PdfDocumentTypeDetector.detectFromText(SampleEspelhoFixtures.SETEMBRO_2026)
        )
        assertEquals(
            DetectedPdfDocumentType.UNKNOWN,
            PdfDocumentTypeDetector.detectFromText("Documento qualquer sem marcador")
        )
    }

    private class EmptyHolidayRepo : HolidayRepository {
        private val flow = MutableStateFlow<List<Holiday>>(emptyList())
        override fun observeHolidaysForYear(year: Int): Flow<List<Holiday>> = flow
        override suspend fun syncHolidaysIfNeeded(year: Int, stateUf: String, cityName: String, forceRefresh: Boolean) =
            Result.success(emptyList<Holiday>())
        override suspend fun getHolidayOnDate(isoDate: String): Holiday? = null
    }

    private class EmptyCompRepo : CompensationRepository {
        private val flow = MutableStateFlow<List<CompensationRequest>>(emptyList())
        override fun observeCompensations(): Flow<List<CompensationRequest>> = flow
        override suspend fun scheduleCompensation(request: CompensationRequest): Long = 1L
        override suspend fun deleteCompensation(id: Long) = Unit
    }
}
