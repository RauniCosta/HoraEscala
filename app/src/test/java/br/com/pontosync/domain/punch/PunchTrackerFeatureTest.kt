package br.com.pontosync.domain.punch

import br.com.pontosync.data.local.InMemoryPunchReminderConfigRepository
import br.com.pontosync.data.reminder.NoOpPunchReminderController
import br.com.pontosync.data.repository.InMemoryPunchReceiptRepository
import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.HolidayScope
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.PunchSlotLabel
import br.com.pontosync.domain.parser.PunchReceiptParser
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.usecase.ComputeNextPunchReminderUseCase
import br.com.pontosync.ui.punch.PunchTrackerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class PunchTrackerFeatureTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val parser = PunchReceiptParser()
    private val computeUseCase = ComputeNextPunchReminderUseCase()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `PunchReceiptParser deve extrair comprovantes em lote no padrao Portaria 671 com deduplicacao por NSR`() {
        val sampleText = """
            COMPROVANTE DE REGISTRO DE
            PONTO DO TRABALHADOR
            SENAC SERVICO NAC DE APREND
             COMERCIAL
            CNPJ/CPF: 03709814/0034-56
            RUA ALFREDO LOPES PINTO,
            1345, VILA TEIXEIRA,
            FRANCA-SP
            NOME: COLABORADOR EXEMPLO
            CPF: 000000000-00
            NSR: 963636401
            04/11/2026 18:03
            INPI: 902201450
            49890b3f553cd091d75693c24d1
            98f2ef7c879f0994f95e3472d29
            6778aba99a
            COMPROVANTE DE REGISTRO DE
            PONTO DO TRABALHADOR
            SENAC SERVICO NAC DE APREND
             COMERCIAL
            CNPJ/CPF: 03709814/0034-56
            RUA ALFREDO LOPES PINTO,
            1345, VILA TEIXEIRA,
            FRANCA-SP
            NOME: COLABORADOR EXEMPLO
            CPF: 000000000-00
            NSR: 963676870
            04/11/2026 22:38
            INPI: 902201450
            e22a2b47717303ab7191059e83c
            4d467d2cfa791068b6956d77c53
            012d6d6163
            COMPROVANTE DE REGISTRO DE
            PONTO DO TRABALHADOR
            SENAC SERVICO NAC DE APREND
             COMERCIAL
            CNPJ/CPF: 03709814/0034-56
            RUA ALFREDO LOPES PINTO,
            1345, VILA TEIXEIRA,
            FRANCA-SP
            NOME: COLABORADOR EXEMPLO
            CPF: 000000000-00
            NSR: 963636401
            04/11/2026 18:03
            INPI: 902201450
            49890b3f553cd091d75693c24d1
            98f2ef7c879f0994f95e3472d29
            6778aba99a
        """.trimIndent()

        val parsed = parser.parse(sampleText, PunchReceiptSource.PDF_IMPORT).getOrThrow()
        assertEquals(2, parsed.size)

        val first = parsed[0]
        assertEquals("963636401", first.nsr)
        assertEquals("2026-11-04", first.isoDate)
        assertEquals("18:03", first.time)
        assertEquals("03709814/0034-56", first.employerCnpj)
        assertEquals("COLABORADOR EXEMPLO", first.employeeName)
        assertEquals("902201450", first.inpi)
        assertEquals(64, first.authHash.length)
        assertTrue(first.authHash.startsWith("49890b3f"))

        val second = parsed[1]
        assertEquals("963676870", second.nsr)
        assertEquals("22:38", second.time)
        assertEquals(64, second.authHash.length)
    }

    @Test
    fun `PunchReceiptParser deve suportar fallback colunar de PDF em grade 3x3`() {
        val columnMergedText = """
            COMPROVANTE DE REGISTRO DE   COMPROVANTE DE REGISTRO DE   COMPROVANTE DE REGISTRO DE
            PONTO DO TRABALHADOR         PONTO DO TRABALHADOR         PONTO DO TRABALHADOR
            CNPJ/CPF: 03709814/0034-56   CNPJ/CPF: 03709814/0034-56   CNPJ/CPF: 03709814/0034-56
            NOME: COLABORADOR EXEMPLO    NOME: COLABORADOR EXEMPLO    NOME: COLABORADOR EXEMPLO
            CPF: 000000000-00            CPF: 000000000-00            CPF: 000000000-00
            NSR: 963292011               NSR: 963636401               NSR: 963676870
            03/11/2026 17:38             04/11/2026 18:03             04/11/2026 22:38
            INPI: 902201450              INPI: 902201450              INPI: 902201450
        """.trimIndent()

        val parsed = parser.parse(columnMergedText, PunchReceiptSource.PDF_IMPORT).getOrThrow()
        assertEquals(3, parsed.size)
        assertEquals(listOf("963292011", "963636401", "963676870"), parsed.map { it.nsr })
        assertEquals(listOf("17:38", "18:03", "22:38"), parsed.map { it.time })
    }

    @Test
    fun `ComputeNextPunchReminderUseCase deve respeitar escala, antecedencia, batida ja coletada, feriado e compensacao`() {
        val config = PunchReminderConfig(
            enabled = true,
            scaleCode = "P1383",
            leadMinutes = 5,
            skipHolidays = true,
            skipCompensations = true
        )

        // Segunda 14/12/2026 às 13:00 -> próximo alerta deve ser Entrada (13:30) disparando às 13:25
        val mondayMorning = LocalDateTime.of(2026, 12, 14, 13, 0)
        val firstReminder = computeUseCase.computeNextReminder(mondayMorning, config)
        assertNotNull(firstReminder)
        assertEquals(LocalDate.of(2026, 12, 14), firstReminder!!.expectedPunchDate)
        assertEquals(LocalTime.of(13, 30), firstReminder.expectedPunchTime)
        assertEquals(LocalTime.of(13, 25), firstReminder.triggerDateTime.toLocalTime())
        assertEquals(PunchSlotLabel.ENTRADA, firstReminder.slotLabel)

        // Se o comprovante da Entrada (13:15) já foi coletado, pula direto para Saída intervalo (17:30 -> 17:25)
        val collectedEntry = listOf(
            PunchReceipt(nsr = "1001", isoDate = "2026-12-14", time = "13:15")
        )
        val afterEntryReminder = computeUseCase.computeNextReminder(
            now = mondayMorning,
            config = config,
            collectedReceipts = collectedEntry
        )
        assertNotNull(afterEntryReminder)
        assertEquals(LocalTime.of(17, 30), afterEntryReminder!!.expectedPunchTime)
        assertEquals(LocalTime.of(17, 25), afterEntryReminder.triggerDateTime.toLocalTime())
        assertEquals(PunchSlotLabel.SAIDA_INTERVALO, afterEntryReminder.slotLabel)

        // Se Segunda (14/12) for feriado e Terça (15/12) tiver compensação agendada, pula para Quarta (16/12 18:30 -> 18:25)
        val holidays = mapOf(
            "2026-12-14" to Holiday("2026-12-14", "Feriado Municipal", HolidayScope.MUNICIPAL)
        )
        val compensations = mapOf(
            "2026-12-15" to CompensationRequest(
                id = 1L,
                targetDate = "2026-12-15",
                requestedMinutes = 476,
                justification = "Compensação"
            )
        )
        val skippedReminder = computeUseCase.computeNextReminder(
            now = mondayMorning,
            config = config,
            holidaysByIsoDate = holidays,
            compensationsByIsoDate = compensations
        )
        assertNotNull(skippedReminder)
        assertEquals(LocalDate.of(2026, 12, 16), skippedReminder!!.expectedPunchDate)
        assertEquals(LocalTime.of(18, 30), skippedReminder.expectedPunchTime)
        assertEquals(LocalTime.of(18, 25), skippedReminder.triggerDateTime.toLocalTime())

        // Desativado -> retorna null
        assertNull(computeUseCase.computeNextReminder(mondayMorning, config.copy(enabled = false)))
    }

    @Test
    fun `PunchTrackerViewModel deve capturar comprovante, detectar marcação impar, atualizar lembrete e deduplicar`() = runTest {
        val receiptRepo = InMemoryPunchReceiptRepository()
        val configRepo = InMemoryPunchReminderConfigRepository(
            PunchReminderConfig(enabled = false, scaleCode = "P1383", leadMinutes = 10)
        )
        val holidayRepo = FakeEmptyHolidayRepository()
        val compRepo = FakeEmptyCompensationRepository()
        val reminderController = NoOpPunchReminderController()

        // Quarta-feira 16/12/2026 às 18:10 (escala P1383: 18:30 e 22:26)
        val fixedNow = LocalDateTime.of(2026, 12, 16, 18, 10)
        val vm = PunchTrackerViewModel(
            receiptRepository = receiptRepo,
            configRepository = configRepo,
            holidayRepository = holidayRepo,
            compensationRepository = compRepo,
            reminderController = reminderController,
            parser = parser,
            computeUseCase = computeUseCase,
            nowProvider = { fixedNow }
        )

        // Ativa lembretes -> agenda 18:20 (10 min antes de 18:30)
        vm.setRemindersEnabled(true)
        assertTrue(vm.uiState.value.config.enabled)
        assertEquals(1, reminderController.rescheduleCount)
        assertEquals(LocalTime.of(18, 20), vm.uiState.value.nextReminder!!.triggerDateTime.toLocalTime())

        // Captura automática da Entrada (18:12) via PontoWeb
        val entryReceiptText = """
            COMPROVANTE DE REGISTRO DE
            PONTO DO TRABALHADOR
            SENAC SERVICO NAC DE APREND COMERCIAL
            CNPJ/CPF: 03709814/0034-56
            NOME: COLABORADOR EXEMPLO
            CPF: 000000000-00
            NSR: 970000001
            16/12/2026 18:12
            INPI: 902201450
            aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
        """.trimIndent()
        vm.captureReceiptText(entryReceiptText, PunchReceiptSource.WEBVIEW_AUTO)

        assertEquals(1, vm.uiState.value.totalReceiptsCount)
        assertTrue(vm.uiState.value.todayTracking!!.isOddPunchCount)
        assertEquals(1, vm.uiState.value.todayTracking!!.collectedExpectedCount)
        assertEquals(2, reminderController.rescheduleCount) // reagendou automaticamente para 22:26!
        assertEquals(LocalTime.of(22, 16), vm.uiState.value.nextReminder!!.triggerDateTime.toLocalTime())
        assertTrue(vm.uiState.value.portalCaptureBanner!!.contains("970000001"))

        // Reenvio duplicado do mesmo NSR não aumenta a contagem
        vm.captureReceiptText(entryReceiptText, PunchReceiptSource.WEBVIEW_AUTO)
        assertEquals(1, vm.uiState.value.totalReceiptsCount)

        // Captura da Saída (22:28) fecha o dia sem marcação ímpar
        val exitReceiptText = entryReceiptText
            .replace("970000001", "970000002")
            .replace("18:12", "22:28")
        vm.captureReceiptText(exitReceiptText, PunchReceiptSource.WEBVIEW_AUTO)

        assertEquals(2, vm.uiState.value.totalReceiptsCount)
        assertFalse(vm.uiState.value.todayTracking!!.isOddPunchCount)
        assertTrue(vm.uiState.value.todayTracking!!.isAllExpectedCollected)
        assertEquals(256, vm.uiState.value.todayTracking!!.workedMinutes) // 4h16 = 256 min

        // Teste de notificação e desativação
        vm.sendTestNotification()
        assertEquals(1, reminderController.testNotificationCount)

        vm.setRemindersEnabled(false)
        assertEquals(1, reminderController.cancelCount)
        assertNull(vm.uiState.value.nextReminder)
    }

    private class FakeEmptyHolidayRepository : HolidayRepository {
        private val flow = MutableStateFlow<List<Holiday>>(emptyList())
        override fun observeHolidaysForYear(year: Int): Flow<List<Holiday>> = flow
        override suspend fun syncHolidaysIfNeeded(
            year: Int,
            stateUf: String,
            cityName: String,
            forceRefresh: Boolean
        ): Result<List<Holiday>> = Result.success(emptyList())
        override suspend fun getHolidayOnDate(isoDate: String): Holiday? = null
    }

    private class FakeEmptyCompensationRepository : CompensationRepository {
        private val flow = MutableStateFlow<List<CompensationRequest>>(emptyList())
        override fun observeCompensations(): Flow<List<CompensationRequest>> = flow
        override suspend fun scheduleCompensation(request: CompensationRequest): Long = 1L
        override suspend fun deleteCompensation(id: Long) = Unit
    }
}
