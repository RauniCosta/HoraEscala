package br.com.pontosync.domain.justification

import br.com.pontosync.data.pdf.JustificationPdfService
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationPdfLayout
import br.com.pontosync.domain.model.JustificationRow
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.parser.JustificationReportTextParser
import br.com.pontosync.domain.usecase.JustificationRulesEngine
import br.com.pontosync.ui.justification.JustificationViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class JustificationFeatureTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val parser = JustificationReportTextParser()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `deve aplicar regras de Credito, Debito, Impar e Falta anterior vs futura corretamente`() {
        val fillDate = LocalDate.of(2026, 11, 28)

        val credito = JustificationRow("2026-11-04", "04/11/26", "QUA", listOf("18:03", "22:38"), "0:39", JustificationType.CREDITO)
        val debito = JustificationRow("2026-11-05", "05/11/26", "QUI", listOf("13:45", "17:30"), "-0:15", JustificationType.DEBITO)
        val impar = JustificationRow("2026-11-19", "19/11/26", "QUI", listOf("17:55"), "-4:00", JustificationType.IMPAR)
        val faltaPassada = JustificationRow("2026-11-27", "27/11/26", "SEX", emptyList(), "-5:56", JustificationType.FALTA)
        val faltaFutura = JustificationRow("2026-11-30", "30/11/26", "SEG", emptyList(), "-7:56", JustificationType.FALTA)
        val diaNormal = JustificationRow("2026-11-03", "03/11/26", "TER", listOf("13:15", "17:38", "18:40", "22:30"), "0:15", JustificationType.NONE)

        // Exigência de justificativa
        assertTrue(JustificationRulesEngine.requiresJustification(credito, fillDate))
        assertTrue(JustificationRulesEngine.requiresJustification(debito, fillDate))
        assertTrue(JustificationRulesEngine.requiresJustification(impar, fillDate))
        assertTrue(JustificationRulesEngine.requiresJustification(faltaPassada, fillDate))
        assertFalse(JustificationRulesEngine.requiresJustification(faltaFutura, fillDate))
        assertTrue(JustificationRulesEngine.isFutureAbsence(faltaFutura, fillDate))
        assertFalse(JustificationRulesEngine.requiresJustification(diaNormal, fillDate))

        // Crédito e Débito: basta Motivo
        assertFalse(JustificationRulesEngine.isRowComplete(credito, fillDate))
        assertTrue(JustificationRulesEngine.isRowComplete(credito.copy(reason = "Demanda extra"), fillDate))
        assertTrue(JustificationRulesEngine.isRowComplete(debito.copy(reason = "Alteração de horário"), fillDate))

        // Ímpar: exige Motivo + marcação faltante válida
        assertFalse(JustificationRulesEngine.isRowComplete(impar.copy(reason = "Esquecimento"), fillDate))
        assertFalse(JustificationRulesEngine.isRowComplete(impar.copy(missingPunches = mapOf(1 to "13:30")), fillDate))
        assertFalse(JustificationRulesEngine.isRowComplete(impar.copy(reason = "Esquecimento", missingPunches = mapOf(1 to "25:99")), fillDate))
        assertTrue(JustificationRulesEngine.isRowComplete(impar.copy(reason = "Esquecimento", missingPunches = mapOf(1 to "13:30")), fillDate))

        // Falta passada: exige Motivo; Falta futura: não exige
        assertFalse(JustificationRulesEngine.isRowComplete(faltaPassada, fillDate))
        assertTrue(JustificationRulesEngine.isRowComplete(faltaPassada.copy(reason = "Carta de compensação"), fillDate))
        assertTrue(JustificationRulesEngine.isRowComplete(faltaFutura, fillDate))
    }

    @Test
    fun `deve extrair o PDF real docs JUSTIFICATIVA PONTO_11 e validar contagem em 28-11-2026 e 01-12-2026`() {
        val pdfFile = listOf(
            File("../docs/JUSTIFICATIVA PONTO_11.pdf"),
            File("docs/JUSTIFICATIVA PONTO_11.pdf")
        ).firstOrNull { it.exists() }
        assumeTrue("Arquivo docs/JUSTIFICATIVA PONTO_11.pdf não encontrado no ambiente", pdfFile != null)

        val pagesText = extractPagesWithJvmPdfBox(pdfFile!!)
        assertEquals(3, pagesText.size)

        val doc = parser.parse(pagesText).getOrThrow()
        assertEquals("01/11/2026", doc.periodStart)
        assertEquals("30/11/2026", doc.periodEnd)
        assertEquals("-6:03", doc.totalBalance)
        assertEquals(30, doc.rows.size)
        assertEquals(15, doc.rows.count { it.pageIndex == 0 })
        assertEquals(15, doc.rows.count { it.pageIndex == 1 })

        // Verifica tipos extraídos no documento real
        assertEquals(7, doc.rows.count { it.type == JustificationType.CREDITO })
        assertEquals(2, doc.rows.count { it.type == JustificationType.IMPAR })
        assertEquals(4, doc.rows.count { it.type == JustificationType.FALTA })

        // Escala oficial extraída da página 3
        assertEquals(listOf("13:30", "17:30"), doc.weekdaySchedule["QUI"])
        assertEquals(listOf("13:30", "17:30", "18:30", "22:26"), doc.weekdaySchedule["TER"])

        // Em 28/11/2026: 7 Crédito + 2 Ímpar + 3 Faltas passadas (25, 26, 27) = 12 obrigatórias; 30/11 ignorada
        val summaryNov28 = JustificationRulesEngine.validateDocument(doc, LocalDate.of(2026, 11, 28))
        assertEquals(12, summaryNov28.requiredCount)
        assertEquals(1, summaryNov28.ignoredFutureAbsencesCount)
        assertEquals(0, summaryNov28.completedCount)

        // Em 01/12/2026: 30/11 agora é passada -> 13 obrigatórias, 0 ignoradas
        val summaryDec01 = JustificationRulesEngine.validateDocument(doc, LocalDate.of(2026, 12, 1))
        assertEquals(13, summaryDec01.requiredCount)
        assertEquals(0, summaryDec01.ignoredFutureAbsencesCount)

        // Sugestão de slots faltantes para os dois dias Ímpar reais
        val impar19 = doc.rows.first { it.isoDate == "2026-11-19" }
        assertEquals(listOf(1), JustificationRulesEngine.suggestMissingSlots(impar19, doc))
        val impar24 = doc.rows.first { it.isoDate == "2026-11-24" }
        assertEquals(listOf(2, 3, 4), JustificationRulesEngine.suggestMissingSlots(impar24, doc))
    }

    @Test
    fun `deve sobrepor motivo e marcacoes faltantes no PDF real mantendo falta futura em branco`() {
        val pdfFile = listOf(
            File("../docs/JUSTIFICATIVA PONTO_11.pdf"),
            File("docs/JUSTIFICATIVA PONTO_11.pdf")
        ).firstOrNull { it.exists() }
        assumeTrue("Arquivo docs/JUSTIFICATIVA PONTO_11.pdf não encontrado no ambiente", pdfFile != null)

        val fillDate = LocalDate.of(2026, 11, 28)
        val parsed = parser.parse(extractPagesWithJvmPdfBox(pdfFile!!)).getOrThrow()

        val filledDoc = parsed.copy(
            rows = parsed.rows.map { row ->
                when (row.isoDate) {
                    "2026-11-04" -> row.copy(reason = "Atendimento estendido turma noite")
                    "2026-11-19" -> row.copy(reason = "Esquecimento entrada", missingPunches = mapOf(1 to "13:30"))
                    "2026-11-27" -> row.copy(reason = "Carta de compensacao")
                    "2026-11-30" -> row.copy(reason = "NAO_DEVE_APARECER_FALTA_FUTURA")
                    else -> row
                }
            }
        )

        val outputBytes = stampPdfWithJvmPdfBox(pdfFile.readBytes(), filledDoc, fillDate)
        val outputPages = PDDocument.load(outputBytes).use { doc ->
            (1..doc.numberOfPages).map { p ->
                PDFTextStripper().apply {
                    sortByPosition = true
                    startPage = p
                    endPage = p
                }.getText(doc)
            }
        }

        assertTrue(outputPages[0].contains("Atendimento estendido turma noite"))
        assertTrue(outputPages[1].contains("Esquecimento entrada"))
        assertTrue(outputPages[1].contains("13:30"))
        assertTrue(outputPages[1].contains("Carta de compensacao"))
        assertFalse(outputPages[1].contains("NAO_DEVE_APARECER_FALTA_FUTURA"))
    }

    @Test
    fun `JustificationViewModel deve gerenciar preenchimento, mascara HH MM e exportacao`() = runTest {
        val samplePages = listOf(
            """
            Unidade: SENAC FRANCA
            Depto.: FRA - REDES E INFRA ESTRUTURA
            ID: 1327585 Nome: COLABORADOR TESTE Cargo: MONITOR - 30H
            Período: 01/11/2026 a 30/11/2026
            04/11/26 QUA 18:03 22:38 0:39 Crédito
            19/11/26 QUI 17:55 -4:00 Ímpar
            27/11/26 SEX -5:56 Falta
            30/11/26 SEG -7:56 Falta
            Total -9:17
            QUI 13:30 17:30
            """.trimIndent()
        )

        val fakePdfService = object : JustificationPdfService {
            override suspend fun extractPagesText(pdfBytes: ByteArray): Result<List<String>> =
                Result.success(samplePages)

            override suspend fun generateFilledPdf(
                originalPdfBytes: ByteArray,
                document: JustificationDocument,
                fillDate: LocalDate
            ): Result<ByteArray> = Result.success("PDF_PREENCHIDO_OK".toByteArray())
        }

        val vm = JustificationViewModel(
            pdfService = fakePdfService,
            parser = parser,
            initialFillDate = LocalDate.of(2026, 11, 28)
        )

        vm.importJustificationPdf("PDF_FAKE".toByteArray())
        assertFalse(vm.uiState.value.isError)
        assertEquals(3, vm.uiState.value.validation.requiredCount)
        assertEquals(1, vm.uiState.value.validation.ignoredFutureAbsencesCount)
        assertEquals("2026-11-04", vm.uiState.value.expandedRowDate)

        // Preenche Crédito, Ímpar (com máscara 1330 -> 13:30) e Falta passada
        vm.updateRowReason("2026-11-04", "Demanda extra")
        vm.updateRowReason("2026-11-19", "Esquecimento registro")
        vm.updateMissingPunch("2026-11-19", 1, "1330")
        vm.updateRowReason("2026-11-27", "Carta de compensação")

        val imparRow = vm.uiState.value.document!!.rows.first { it.isoDate == "2026-11-19" }
        assertEquals("13:30", imparRow.missingPunches[1])
        assertTrue(vm.uiState.value.validation.isReadyToExport)
        assertEquals(3, vm.uiState.value.validation.completedCount)

        // Exporta com destinatário e remetente personalizados
        vm.updateSenderName("Ana Paula")
        vm.updateRecipientEmail("rh@empresa.com")

        var exportedName: String? = null
        var exportedSize = 0
        var exportedRecipient: String? = null
        var exportedSubject: String? = null
        vm.exportFilledPdf { bytes, fileName, emailPayload ->
            exportedSize = bytes.size
            exportedName = fileName
            exportedRecipient = emailPayload.recipientEmail
            exportedSubject = emailPayload.subject
        }
        assertNotNull(exportedName)
        assertEquals("JUSTIFICATIVA_PONTO_11_2026_PREENCHIDA.pdf", exportedName)
        assertEquals("rh@empresa.com", exportedRecipient)
        assertTrue(exportedSubject!!.contains("Ana Paula"))
        assertTrue(exportedSize > 0)
    }

    @Test
    fun `JustificationPdfLayout deve quebrar motivos longos em no maximo 2 linhas WinAnsi`() {
        val longReason = "Alteração pontual de horário solicitada pela coordenação para atendimento especial de turma em laboratório"
        val lines = JustificationPdfLayout.wrapMotivoText(longReason)
        assertEquals(2, lines.size)
        assertTrue(lines.all { it.length <= JustificationPdfLayout.MAX_CHARS_PER_WRAPPED_LINE })
    }

    private fun extractPagesWithJvmPdfBox(pdfFile: File): List<String> {
        return PDDocument.load(pdfFile).use { doc ->
            (1..doc.numberOfPages).map { pageNum ->
                PDFTextStripper().apply {
                    sortByPosition = true
                    startPage = pageNum
                    endPage = pageNum
                }.getText(doc)
            }
        }
    }

    private fun stampPdfWithJvmPdfBox(
        originalBytes: ByteArray,
        document: JustificationDocument,
        fillDate: LocalDate
    ): ByteArray {
        val rowsByPage = document.rows
            .filter { JustificationRulesEngine.requiresJustification(it, fillDate) }
            .groupBy { it.pageIndex }

        return PDDocument.load(originalBytes).use { pdfDoc ->
            rowsByPage.forEach { (pageIndex, pageRows) ->
                val page = pdfDoc.getPage(pageIndex)
                PDPageContentStream(pdfDoc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                    for (row in pageRows) {
                        val rowBottomY = JustificationPdfLayout.rowBottomY(row.rowIndexOnPage)
                        if (row.type == JustificationType.IMPAR) {
                            row.missingPunches.forEach { (slot, time) ->
                                if (JustificationRulesEngine.isValidTimeFormat(time)) {
                                    stream.beginText()
                                    stream.setFont(PDType1Font.HELVETICA, JustificationPdfLayout.MARCACAO_FONT_SIZE)
                                    stream.newLineAtOffset(
                                        JustificationPdfLayout.marcacaoX(slot),
                                        rowBottomY + JustificationPdfLayout.SINGLE_LINE_OFFSET_Y
                                    )
                                    stream.showText(time)
                                    stream.endText()
                                }
                            }
                        }
                        if (row.reason.isNotBlank()) {
                            val lines = JustificationPdfLayout.wrapMotivoText(row.reason)
                            stream.beginText()
                            stream.setFont(PDType1Font.HELVETICA, JustificationPdfLayout.SINGLE_LINE_FONT_SIZE)
                            stream.newLineAtOffset(
                                JustificationPdfLayout.MOTIVO_START_X,
                                rowBottomY + JustificationPdfLayout.SINGLE_LINE_OFFSET_Y
                            )
                            stream.showText(lines.first())
                            stream.endText()
                        }
                    }
                }
            }
            val out = ByteArrayOutputStream()
            pdfDoc.save(out)
            out.toByteArray()
        }
    }
}
