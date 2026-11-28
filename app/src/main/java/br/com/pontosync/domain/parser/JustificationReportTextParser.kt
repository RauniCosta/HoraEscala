package br.com.pontosync.domain.parser

import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationRow
import br.com.pontosync.domain.model.JustificationType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Parser determinístico puro para o Relatório de Justificativa de Ponto (RVE0202R).
 * Recebe o texto extraído página a página (PDFTextStripper com sortByPosition=true)
 * preservando pageIndex e rowIndexOnPage para posterior preenchimento vetorial no PDF.
 */
class JustificationReportTextParser {

    private val fullDateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private val rowStartRegex = Regex("""^(\d{2}/\d{2}/\d{2})\s+(DOM|SEG|TER|QUA|QUI|SEX|SAB)\b(.*)$""")
    private val timeTokenRegex = Regex("""^\d{2}:\d{2}$""")
    private val balanceTokenRegex = Regex("""^-?\d{1,2}:\d{2}$""")
    private val periodRegex = Regex("""Per[ií]odo:\s*(\d{2}/\d{2}/\d{4})\s+a\s+(\d{2}/\d{2}/\d{4})""")
    private val unitRegex = Regex("""Unidade:\s*(.+)$""")
    private val deptRegex = Regex("""Depto\.?:\s*(.+)$""")
    private val idNameCargoRegex = Regex("""ID:\s*(\d+)\s+Nome:\s*(.+?)\s+Cargo:\s*(.+)$""")
    private val idOnlyRegex = Regex("""ID:\s*(\d+)""")
    private val nameOnlyRegex = Regex("""Nome:\s*([^:]+?)(?:\s+Cargo:|$)""")
    private val cargoOnlyRegex = Regex("""Cargo:\s*(.+)$""")
    private val totalRegex = Regex("""Total\s+(-?\d{1,2}:\d{2})""")
    private val scheduleLineRegex = Regex("""^(SEG|TER|QUA|QUI|SEX)\s+((?:\d{2}:\d{2}\s*)+)$""")

    fun parse(pageTexts: List<String>): Result<JustificationDocument> = runCatching {
        require(pageTexts.isNotEmpty() && pageTexts.any { it.isNotBlank() }) {
            "O arquivo PDF de justificativa está vazio."
        }

        val combinedText = pageTexts.joinToString("\n")
        val allLines = combinedText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val periodMatch = periodRegex.find(combinedText)
        val periodStart = periodMatch?.groupValues?.get(1).orEmpty()
        val periodEnd = periodMatch?.groupValues?.get(2).orEmpty()
        val defaultCentury = deriveCentury(periodStart)

        val unit = extractFirstMatch(allLines, unitRegex)
        val department = extractFirstMatch(allLines, deptRegex)
        val (employeeId, employeeName, role) = extractEmployeeMeta(allLines)
        val totalBalance = totalRegex.find(combinedText)?.groupValues?.get(1).orEmpty()
        val weekdaySchedule = extractWeekdaySchedule(allLines)

        val rows = mutableListOf<JustificationRow>()
        pageTexts.forEachIndexed { pageIdx, pageText ->
            parseRowsOnPage(
                pageText = pageText,
                pageIndex = pageIdx,
                century = defaultCentury,
                output = rows
            )
        }

        require(rows.isNotEmpty()) {
            "Não foram encontrados registros diários no padrão RVE0202R (DD/MM/AA)."
        }

        JustificationDocument(
            unit = unit,
            department = department,
            employeeId = employeeId,
            employeeName = employeeName,
            role = role,
            periodStart = periodStart,
            periodEnd = periodEnd,
            totalBalance = totalBalance,
            rows = rows,
            weekdaySchedule = weekdaySchedule
        )
    }

    private fun parseRowsOnPage(
        pageText: String,
        pageIndex: Int,
        century: Int,
        output: MutableList<JustificationRow>
    ) {
        val lines = pageText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        var rowIndexOnPage = 0
        var pendingHolidayNote = ""

        for (line in lines) {
            if (line.startsWith("FERIADO", ignoreCase = true)) {
                pendingHolidayNote = line
                continue
            }

            val match = rowStartRegex.find(line) ?: continue
            val displayDate = match.groupValues[1]
            val dow = match.groupValues[2]
            val remainder = match.groupValues[3].trim()

            val isoDate = parseShortDateToIso(displayDate, century)
            val parsedTail = parseRowRemainder(remainder, pendingHolidayNote)
            pendingHolidayNote = ""

            output.add(
                JustificationRow(
                    isoDate = isoDate,
                    displayDate = displayDate,
                    dayOfWeek = dow,
                    registeredPunches = parsedTail.punches,
                    dayBalance = parsedTail.balance,
                    type = parsedTail.type,
                    existingNote = parsedTail.note,
                    pageIndex = pageIndex,
                    rowIndexOnPage = rowIndexOnPage
                )
            )
            rowIndexOnPage++
        }
    }

    private data class ParsedRowTail(
        val punches: List<String>,
        val balance: String,
        val type: JustificationType,
        val note: String
    )

    private fun parseRowRemainder(remainder: String, pendingHolidayNote: String): ParsedRowTail {
        val tokens = remainder.split(Regex("""\s+""")).filter { it.isNotBlank() }
        val punches = mutableListOf<String>()
        var balance = "0:00"
        var balanceFound = false
        var type = JustificationType.NONE
        val noteTokens = mutableListOf<String>()

        var idx = 0
        while (idx < tokens.size) {
            val token = tokens[idx]
            val remainingTokens = tokens.size - idx
            when {
                !balanceFound && isLikelyPunch(token, tokens, idx) -> {
                    punches.add(token)
                }
                !balanceFound && balanceTokenRegex.matches(token) -> {
                    balance = token
                    balanceFound = true
                }
                balanceFound && type == JustificationType.NONE && JustificationType.fromRaw(token) != JustificationType.NONE -> {
                    type = JustificationType.fromRaw(token)
                }
                remainingTokens > 0 -> {
                    noteTokens.add(token)
                }
            }
            idx++
        }

        val inlineNote = noteTokens.joinToString(" ").trim()
        val finalNote = when {
            inlineNote.isNotBlank() -> inlineNote
            pendingHolidayNote.isNotBlank() -> pendingHolidayNote
            else -> ""
        }

        return ParsedRowTail(
            punches = punches,
            balance = balance,
            type = type,
            note = finalNote
        )
    }

    /**
     * Na linha do relatório RVE0202R, todas as marcações têm 2 dígitos na hora (HH:MM) e vêm ANTES
     * do saldo do dia (que é o último token numérico H:MM ou -H:MM antes do tipo de justificativa).
     */
    private fun isLikelyPunch(token: String, allTokens: List<String>, currentIndex: Int): Boolean {
        if (!timeTokenRegex.matches(token)) return false
        val hasAnotherTimeOrBalanceAhead = allTokens
            .drop(currentIndex + 1)
            .any { balanceTokenRegex.matches(it) }
        return hasAnotherTimeOrBalanceAhead
    }

    private fun extractFirstMatch(lines: List<String>, regex: Regex): String {
        for (line in lines) {
            val m = regex.find(line)
            if (m != null) return m.groupValues[1].trim()
        }
        return ""
    }

    private fun extractEmployeeMeta(lines: List<String>): Triple<String, String, String> {
        for (line in lines) {
            val full = idNameCargoRegex.find(line)
            if (full != null) {
                return Triple(
                    full.groupValues[1].trim(),
                    full.groupValues[2].trim(),
                    full.groupValues[3].trim()
                )
            }
        }
        val id = extractFirstMatch(lines, idOnlyRegex)
        val name = extractFirstMatch(lines, nameOnlyRegex)
        val cargo = extractFirstMatch(lines, cargoOnlyRegex)
        return Triple(id, name, cargo)
    }

    private fun extractWeekdaySchedule(lines: List<String>): Map<String, List<String>> {
        val result = mutableMapOf<String, List<String>>()
        for (line in lines) {
            val m = scheduleLineRegex.find(line) ?: continue
            val day = m.groupValues[1]
            val times = m.groupValues[2].trim().split(Regex("""\s+""")).filter { timeTokenRegex.matches(it) }
            if (times.isNotEmpty()) {
                result[day] = times
            }
        }
        return result
    }

    private fun deriveCentury(periodStart: String): Int {
        val parsed = runCatching { LocalDate.parse(periodStart, fullDateFmt) }.getOrNull()
        return if (parsed != null) (parsed.year / 100) * 100 else 2000
    }

    private fun parseShortDateToIso(shortDate: String, century: Int): String {
        val parts = shortDate.split("/")
        if (parts.size != 3) return shortDate
        val day = parts[0].toIntOrNull() ?: return shortDate
        val month = parts[1].toIntOrNull() ?: return shortDate
        val year2 = parts[2].toIntOrNull() ?: return shortDate
        return LocalDate.of(century + year2, month, day).toString()
    }
}
