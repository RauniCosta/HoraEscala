package br.com.pontosync.domain.parser

import br.com.pontosync.domain.model.DailyPunch
import br.com.pontosync.domain.model.DayType
import br.com.pontosync.domain.model.EmployeeInfo
import br.com.pontosync.domain.model.PayrollVerba
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.VerbaCode
import br.com.pontosync.domain.model.WorkScheduleEntry

class EspelhoPontoTextParser {

    fun parse(rawText: String): Result<TimeCardSheet> = runCatching {
        require(rawText.isNotBlank()) { "Texto do espelho de ponto está vazio." }

        val rawLines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val normalizedLines = mergeBrokenPunchLines(rawLines)

        val employee = parseEmployeeInfo(normalizedLines, rawText)
        val schedules = parseSchedules(normalizedLines)
        val punches = parseDailyPunches(normalizedLines)
        val verbas = parseVerbas(normalizedLines)
        val acceptance = parseDigitalAcceptance(rawText)

        require(punches.isNotEmpty() || verbas.isNotEmpty()) {
            "Não foram encontradas marcações nem verbas válidas no texto informado."
        }

        val referenceYearMonth = resolveReferenceYearMonth(punches)

        TimeCardSheet(
            referenceYearMonth = referenceYearMonth,
            employee = employee,
            schedules = schedules,
            dailyPunches = punches,
            verbas = verbas,
            digitalAcceptanceTimestamp = acceptance
        )
    }

    private fun mergeBrokenPunchLines(lines: List<String>): List<String> {
        val result = mutableListOf<String>()
        var index = 0
        while (index < lines.size) {
            val current = lines[index]
            if (DATE_START_REGEX.containsMatchIn(current) &&
                !DAY_AND_TYPE_REGEX.containsMatchIn(current) &&
                index + 1 < lines.size &&
                DAY_AND_TYPE_REGEX.containsMatchIn(lines[index + 1]) &&
                !DATE_START_REGEX.containsMatchIn(lines[index + 1])
            ) {
                result.add("$current ${lines[index + 1]}")
                index += 2
            } else {
                result.add(current)
                index += 1
            }
        }
        return result
    }

    private fun parseEmployeeInfo(lines: List<String>, fullText: String): EmployeeInfo {
        val employer = extractAfterLabel(lines, "Empregador", stopTokens = listOf("Chefia"))
            .ifBlank { "Empregador" }
        val cnpj = CNPJ_REGEX.find(fullText)?.value ?: ""
        val employeeName = extractAfterLabel(lines, "Colaborador", stopTokens = listOf("Tipo Colaborador"))
            .ifBlank { "Colaborador" }
        val role = extractAfterLabel(lines, "Cargo")
        val weeklyHours = WEEKLY_HOURS_REGEX.find(role)?.groupValues?.get(1)?.toIntOrNull() ?: 16
        val admissionDate = ADMISSION_DATE_REGEX.find(fullText)?.groupValues?.get(1) ?: ""
        val cpf = CPF_REGEX.find(fullText)?.value ?: ""
        val department = extractAfterLabel(lines, "Departamento")
        val location = extractAfterLabel(lines, "Local")

        return EmployeeInfo(
            employerName = employer,
            cnpj = cnpj,
            employeeName = employeeName,
            role = role,
            weeklyContractHours = weeklyHours,
            admissionDate = admissionDate,
            cpf = cpf,
            department = department,
            location = location
        )
    }

    private fun extractAfterLabel(
        lines: List<String>,
        label: String,
        stopTokens: List<String> = emptyList()
    ): String {
        val line = lines.firstOrNull { it.startsWith("$label ", ignoreCase = true) } ?: return ""
        var value = line.substring(label.length).trim()
        stopTokens.forEach { token ->
            val idx = value.indexOf(token, ignoreCase = true)
            if (idx >= 0) {
                value = value.substring(0, idx).trim()
            }
        }
        return value
    }

    private fun parseSchedules(lines: List<String>): List<WorkScheduleEntry> {
        return lines.mapNotNull { line ->
            val match = SCHEDULE_LINE_REGEX.matchEntire(line) ?: return@mapNotNull null
            val scaleCode = match.groupValues[1].trim()
            val scaleName = match.groupValues[2].trim()
            val turn = match.groupValues[3].toIntOrNull() ?: 1
            val startDate = match.groupValues[4].trim()
            val endDate = match.groupValues[5].trim().ifEmpty { null }
            val scheduleId = match.groupValues[6].trim()
            val timesBlock = match.groupValues[7].trim()
            val mandatoryRaw = match.groupValues[8].trim()

            val times = TIME_TOKEN_REGEX.findAll(timesBlock).map { it.value }.toList()
            if (times.size < 2) return@mapNotNull null

            val entryTime = times.first()
            val exitTime = times.last()
            val intervalStart = if (times.size >= 4) times[1] else null
            val intervalReturn = if (times.size >= 4) times[2] else null
            val mandatory = mandatoryRaw.startsWith("Obrigat", ignoreCase = true)

            WorkScheduleEntry(
                scaleCode = scaleCode,
                scaleName = scaleName,
                turn = turn,
                startDate = startDate,
                endDate = endDate,
                scheduleId = scheduleId,
                entryTime = entryTime,
                intervalStart = intervalStart,
                intervalReturn = intervalReturn,
                exitTime = exitTime,
                mandatoryInterval = mandatory
            )
        }
    }

    private fun parseDailyPunches(lines: List<String>): List<DailyPunch> {
        return lines.mapNotNull { line ->
            val dateMatch = DATE_START_REGEX.find(line) ?: return@mapNotNull null
            val date = dateMatch.groupValues[1]
            val afterDate = line.substring(dateMatch.range.last + 1).trim()

            val dayTypeMatch = DAY_AND_TYPE_REGEX.find(afterDate) ?: return@mapNotNull null
            val prefixNotice = afterDate.substring(0, dayTypeMatch.range.first).trim()
            val dayOfWeek = dayTypeMatch.groupValues[1]
            val dayType = DayType.fromRaw(dayTypeMatch.groupValues[2])
            val tail = afterDate.substring(dayTypeMatch.range.last + 1).trim()

            val times = TIME_TOKEN_REGEX.findAll(tail).map { it.value }.toList()
            val tailWithoutTimes = tail.replace(TIME_TOKEN_REGEX, " ").replace(MULTI_SPACE_REGEX, " ").trim()

            val observationParts = listOf(prefixNotice, tailWithoutTimes)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
            val observation = observationParts.joinToString(" - ")

            DailyPunch(
                date = date,
                dayOfWeek = dayOfWeek,
                dayType = dayType,
                entrada = times.getOrNull(0),
                intervalo = times.getOrNull(1),
                retorno = times.getOrNull(2),
                saida = times.getOrNull(3),
                extraPunches = if (times.size > 4) times.drop(4) else emptyList(),
                observation = observation
            )
        }
    }

    private fun parseVerbas(lines: List<String>): List<PayrollVerba> {
        return lines.mapNotNull { line ->
            val match = VERBA_LINE_REGEX.matchEntire(line) ?: return@mapNotNull null
            val rawCode = match.groupValues[1].trim().uppercase()
            val description = match.groupValues[2].trim()
            val hours = match.groupValues[3].toIntOrNull() ?: return@mapNotNull null
            val minutes = match.groupValues[4].toIntOrNull() ?: return@mapNotNull null

            PayrollVerba(
                rawCode = rawCode,
                verbaCode = VerbaCode.fromRawCode(rawCode),
                description = description,
                hours = hours,
                minutes = minutes
            )
        }
    }

    private fun parseDigitalAcceptance(fullText: String): String? {
        return ACCEPTANCE_REGEX.find(fullText)?.groupValues?.get(1)?.trim()
    }

    private fun resolveReferenceYearMonth(punches: List<DailyPunch>): String {
        val lastDate = punches.lastOrNull()?.date ?: return "2026-01"
        val parts = lastDate.split("/")
        return if (parts.size == 3) {
            "${parts[2]}-${parts[1]}"
        } else {
            "2026-01"
        }
    }

    companion object {
        private val CNPJ_REGEX = Regex("""\b\d{2}\.\d{3}\.\d{3}/\d{4}-\d{2}\b""")
        private val CPF_REGEX = Regex("""\b\d{3}\.\d{3}\.\d{3}-\d{2}\b""")
        private val WEEKLY_HOURS_REGEX = Regex("""(\d{1,2})\s*h\b""", RegexOption.IGNORE_CASE)
        private val ADMISSION_DATE_REGEX = Regex("""Data\s+(\d{2}/\d{2}/\d{4})""")
        private val DATE_START_REGEX = Regex("""^(\d{2}/\d{2}/\d{4})\b""")
        private val DAY_AND_TYPE_REGEX = Regex(
            """\b(Seg|Ter|Qua|Qui|Sex|S[áa]b|Dom)\s+(TRA|COM|DSR)\b""",
            RegexOption.IGNORE_CASE
        )
        private val TIME_TOKEN_REGEX = Regex("""\b([01]\d|2[0-3]):[0-5]\d\b""")
        private val SCHEDULE_LINE_REGEX = Regex(
            """^([A-Z]\d{4})\s*-\s*(.+?)\s+(\d+)\s+(\d{2}/\d{2}/\d{4})(?:\s+(\d{2}/\d{2}/\d{4}))?\s+(\d+)\s+((?:[0-2]\d:[0-5]\d\s+)+)(Obrigat[óo]rio|N[ãa]o)$""",
            RegexOption.IGNORE_CASE
        )
        private val VERBA_LINE_REGEX = Regex(
            """^([A-Z]\d{3})\s*-\s*(.+?)\s+(\d{1,4})\s*:\s*(\d{2})$""",
            RegexOption.IGNORE_CASE
        )
        private val ACCEPTANCE_REGEX = Regex(
            """REALIZADO\s+EM\s+(\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2})""",
            RegexOption.IGNORE_CASE
        )
        private val MULTI_SPACE_REGEX = Regex("""\s+""")
    }
}
