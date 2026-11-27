package br.com.pontosync.domain.parser

import br.com.pontosync.domain.model.DayType
import br.com.pontosync.domain.model.VerbaCode
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class EspelhoPontoTextParserTest {

    private val parser = EspelhoPontoTextParser()

    @Test
    fun `deve extrair cabecalho, escalas P0032, marcacoes e verbas do espelho de Junho 2026 (texto bruto)`() {
        val rawText = """
            ESPELHO DE PONTO
            Empregador Instituicao Exemplo Ltda Chefia
            CNPJ 00.000.000/0001-00 Inscrição ISENTO
            Endereço RUA EXEMPLO, 100 - CENTRO - CIDADE - SP - 00000-000
            Colaborador Colaborador Exemplo
            Cargo Monitor de Educacao Profissional - 16h
            Data 19/05/2026 Tipo Colaborador Funcionario Clt
            Regime Mensalista
            Departamento Tecnologia e Infra Estrutura
            Local UNID01 - Tecnologia e Infra Estrutura
            Escala Turm Data Data Horári Entrad Interva Retorn Saída Intervalo
            P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 17813 18:30 22:26 Obrigatório
            P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 11395 13:30 17:30 Obrigatório
            DATA Entrada Interval Retorn Saída 5.a M. 6.a M. 7.a M. 8.a M. Observação
            01/06/2026 Seg COM Compensado
            02/06/2026 Ter TRA 18:07 22:33
            04/06/2026 CORPUS
            CHRISTI Qui TRA
            05/06/2026 Compensação Sex TRA Compensação
            19/06/2026 Sex TRA 18:01 20:28 Suspensão Jogo brasil
            22/06/2026 Seg COM 13:35 17:30
            24/06/2026 Suspensão
            Jogo Brasil Qua TRA Suspensão Jogo Brasil
            30/06/2026 Ter TRA 18:02 22:35
            Verba Horas
            V003 - Salario 49 : 17
            D036 - Atrasos 04 : 01
            V171 - Adicional Noturno 07 : 11
            V154 - Hora Extra 100% 14 : 21
            C300 - Faltas Abonadas - Ponto 05 : 51
            C502 - Compensacao 03 : 55
            CPF 000.000.000-00
            Colaborador Exemplo
            CONFIRMAÇÃO DE ACEITE DIGITAL REALIZADO EM 04/08/2026 14:25:04
        """.trimIndent()

        val result = parser.parse(rawText)
        assertTrue("Parser deve ter sucesso: ${result.exceptionOrNull()}", result.isSuccess)

        val sheet = result.getOrThrow()
        assertEquals("2026-06", sheet.referenceYearMonth)
        assertEquals("Colaborador Exemplo", sheet.employee.employeeName)
        assertEquals("00.000.000/0001-00", sheet.employee.cnpj)
        assertEquals("000.000.000-00", sheet.employee.cpf)
        assertEquals(16, sheet.employee.weeklyContractHours)
        assertEquals(2, sheet.schedules.size)
        assertEquals("P0032", sheet.schedules[0].scaleCode)
        assertEquals("18:30", sheet.schedules[0].entryTime)
        assertEquals("22:26", sheet.schedules[0].exitTime)

        assertEquals(8, sheet.dailyPunches.size)
        val corpusChristi = sheet.dailyPunches.first { it.date == "04/06/2026" }
        assertEquals("Qui", corpusChristi.dayOfWeek)
        assertEquals(DayType.TRA, corpusChristi.dayType)
        assertTrue(corpusChristi.observation.contains("CORPUS CHRISTI", ignoreCase = true))

        assertEquals(49 * 60 + 17, sheet.minutesForVerba(VerbaCode.V003))
        assertEquals(4 * 60 + 1, sheet.minutesForVerba(VerbaCode.D036))
        assertEquals(7 * 60 + 11, sheet.minutesForVerba(VerbaCode.V171))
        assertEquals(14 * 60 + 21, sheet.minutesForVerba(VerbaCode.V154))
        assertEquals(5 * 60 + 51, sheet.minutesForVerba(VerbaCode.C300))
        assertEquals(3 * 60 + 55, sheet.minutesForVerba(VerbaCode.C502))
        assertEquals("04/08/2026 14:25:04", sheet.digitalAcceptanceTimestamp)
    }

    @Test
    fun `deve extrair escala P1383 30h com 4 batidas de Setembro 2026`() {
        val rawText = """
            ESPELHO DE PONTO
            Empregador Instituicao Exemplo Ltda Chefia
            CNPJ 00.000.000/0001-00 Inscrição ISENTO
            Colaborador Colaborador Exemplo
            Cargo Monitor de Educacao Profissional - 30h
            Data 19/05/2026 Tipo Colaborador Funcionario Clt
            CPF 000.000.000-00
            Departamento Tecnologia e Infra Estrutura
            Local UNID01 - Tecnologia e Infra Estrutura
            Escala Turm Data Data Horári Entrad Interva Retorn Saída Intervalo
            P1383 - Escala P1383 - Mensalista 1 01/09/2026 17813 18:30 22:26 Obrigatório
            P1383 - Escala P1383 - Mensalista 1 01/09/2026 20033 13:30 17:30 18:30 22:26 Não
            P1383 - Escala P1383 - Mensalista 1 01/09/2026 11395 13:30 17:30 Obrigatório
            P1383 - Escala P1383 - Mensalista 1 01/09/2026 3364 16:15 18:45 19:00 22:26 Não
            DATA Entrada Interval Retorn Saída 5.a M. 6.a M. 7.a M. 8.a M. Observação
            01/09/2026 Ter TRA 13:11 17:30 18:30 22:34
            07/09/2026 INDEPENDEN
            CIA DO Seg TRA
            30/09/2026 Qua TRA 18:06 22:36
            Verba Horas
            V003 - Salario 122 : 44
            D036 - Atrasos 00 : 07
            V171 - Adicional Noturno 11 : 03
            V154 - Hora Extra 100% 10 : 48
            CONFIRMAÇÃO DE ACEITE DIGITAL REALIZADO EM 02/11/2026 08:11:02
        """.trimIndent()

        val sheet = parser.parse(rawText).getOrThrow()
        assertEquals("2026-09", sheet.referenceYearMonth)
        assertEquals(30, sheet.employee.weeklyContractHours)
        assertEquals(4, sheet.schedules.size)
        assertEquals("13:30", sheet.schedules[1].entryTime)
        assertEquals("17:30", sheet.schedules[1].intervalStart)
        assertEquals("18:30", sheet.schedules[1].intervalReturn)
        assertEquals("22:26", sheet.schedules[1].exitTime)

        val firstDay = sheet.dailyPunches.first { it.date == "01/09/2026" }
        assertEquals(listOf("13:11", "17:30", "18:30", "22:34"), firstDay.allPunches)
        assertEquals(122 * 60 + 44, sheet.minutesForVerba(VerbaCode.V003))
        assertEquals(7, sheet.minutesForVerba(VerbaCode.D036))
        assertEquals(10 * 60 + 48, sheet.minutesForVerba(VerbaCode.V154))
    }

    @Test
    fun `deve processar todos os 5 PDFs reais da pasta docs sem falhas`() {
        val docsDir = listOf(File("../.docs"), File(".docs")).firstOrNull { it.exists() }
        assumeTrue("Diretório local .docs ausente (ignorado em ambiente sem fixtures privadas)", docsDir != null)

        val expectedByFile = mapOf(
            "ESPELHO_PONTO_6_2026.pdf" to Triple("2026-05", 13, mapOf(
                VerbaCode.V003 to (31 * 60 + 35),
                VerbaCode.V171 to (4 * 60 + 4),
                VerbaCode.V154 to (4 * 60 + 41)
            )),
            "ESPELHO_PONTO_7_2026.pdf" to Triple("2026-06", 30, mapOf(
                VerbaCode.V003 to (49 * 60 + 17),
                VerbaCode.D036 to (4 * 60 + 1),
                VerbaCode.V171 to (7 * 60 + 11),
                VerbaCode.V154 to (14 * 60 + 21),
                VerbaCode.C502 to (3 * 60 + 55)
            )),
            "ESPELHO_PONTO_8_2026.pdf" to Triple("2026-07", 31, mapOf(
                VerbaCode.V003 to (42 * 60 + 35),
                VerbaCode.D036 to (16 * 60 + 39),
                VerbaCode.V171 to (10 * 60 + 13),
                VerbaCode.V154 to (43 * 60 + 36),
                VerbaCode.C502 to (11 * 60 + 47),
                VerbaCode.C503 to (7 * 60 + 55)
            )),
            "ESPELHO_PONTO_9_2026.pdf" to Triple("2026-08", 31, mapOf(
                VerbaCode.V003 to (51 * 60 + 2),
                VerbaCode.D036 to (12 * 60 + 8),
                VerbaCode.V171 to (5 * 60 + 49),
                VerbaCode.V154 to (23 * 60 + 23)
            )),
            "ESPELHO_PONTO_10_2026.pdf" to Triple("2026-09", 30, mapOf(
                VerbaCode.V003 to (122 * 60 + 44),
                VerbaCode.D036 to 7,
                VerbaCode.V171 to (11 * 60 + 3),
                VerbaCode.V154 to (10 * 60 + 48)
            ))
        )

        expectedByFile.forEach { (fileName, expected) ->
            val pdfFile = File(docsDir!!, fileName)
            assertTrue("Arquivo $fileName deve existir", pdfFile.exists())

            val extractedText = PDDocument.load(pdfFile).use { doc ->
                PDFTextStripper().apply { sortByPosition = true }.getText(doc)
            }

            val parsed = parser.parse(extractedText).getOrThrow()
            assertEquals("Competência incorreta em $fileName", expected.first, parsed.referenceYearMonth)
            assertEquals("Quantidade de dias incorreta em $fileName", expected.second, parsed.dailyPunches.size)

            expected.third.forEach { (verbaCode, expectedMinutes) ->
                assertEquals(
                    "Minutos da verba $verbaCode incorretos em $fileName",
                    expectedMinutes,
                    parsed.minutesForVerba(verbaCode)
                )
            }
        }
    }
}
