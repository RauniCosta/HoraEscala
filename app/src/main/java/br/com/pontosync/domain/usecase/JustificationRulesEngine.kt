package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.FixedScaleWeekdayResolver
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationRow
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.JustificationValidationSummary
import java.time.LocalDate

/**
 * Motor determinístico das regras de preenchimento da Justificativa de Ponto (RH / RVE0202R):
 * - Crédito / Débito: obrigatório preencher Motivo.
 * - Ímpar: obrigatório preencher Motivo + ao menos uma marcação faltante válida (HH:MM) em 1ªMar..8ªMar.
 * - Falta: obrigatório preencher Motivo apenas se a data for anterior à data do preenchimento;
 *          se for na data atual ou futura, não deve ser justificada.
 */
object JustificationRulesEngine {

    private val validTimeRegex = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

    fun isValidTimeFormat(value: String): Boolean = validTimeRegex.matches(value.trim())

    fun requiresJustification(row: JustificationRow, fillDate: LocalDate): Boolean {
        return when (row.type) {
            JustificationType.CREDITO,
            JustificationType.DEBITO,
            JustificationType.IMPAR -> true
            JustificationType.FALTA -> {
                val rowDate = runCatching { LocalDate.parse(row.isoDate) }.getOrNull() ?: return false
                rowDate.isBefore(fillDate)
            }
            JustificationType.NONE -> false
        }
    }

    fun isFutureAbsence(row: JustificationRow, fillDate: LocalDate): Boolean {
        if (row.type != JustificationType.FALTA) return false
        val rowDate = runCatching { LocalDate.parse(row.isoDate) }.getOrNull() ?: return false
        return !rowDate.isBefore(fillDate)
    }

    fun isRowComplete(row: JustificationRow, fillDate: LocalDate): Boolean {
        if (!requiresJustification(row, fillDate)) return true
        val hasReason = row.reason.isNotBlank()
        if (!hasReason) return false

        if (row.type == JustificationType.IMPAR) {
            val nonBlankTimes = row.missingPunches.values.map { it.trim() }.filter { it.isNotEmpty() }
            return nonBlankTimes.isNotEmpty() && nonBlankTimes.all { isValidTimeFormat(it) }
        }
        return true
    }

    fun validateDocument(
        document: JustificationDocument,
        fillDate: LocalDate
    ): JustificationValidationSummary {
        val requiredRows = document.rows.filter { requiresJustification(it, fillDate) }
        val completedCount = requiredRows.count { isRowComplete(it, fillDate) }
        val futureAbsences = document.rows.count { isFutureAbsence(it, fillDate) }
        val pendingCount = requiredRows.size - completedCount

        return JustificationValidationSummary(
            requiredCount = requiredRows.size,
            completedCount = completedCount,
            pendingCount = pendingCount,
            ignoredFutureAbsencesCount = futureAbsences,
            isReadyToExport = requiredRows.isNotEmpty() && pendingCount == 0
        )
    }

    /**
     * Retorna os horários esperados da escala para o dia da linha (priorizando a escala extraída
     * do próprio documento do RH, com fallback para FixedScaleWeekdayResolver).
     */
    fun expectedScheduleTimes(
        row: JustificationRow,
        document: JustificationDocument,
        fallbackScaleCode: String = "P1383"
    ): List<String> {
        val fromDoc = document.weekdaySchedule[row.dayOfWeek.uppercase()]
        if (!fromDoc.isNullOrEmpty()) return fromDoc

        val shift = FixedScaleWeekdayResolver.resolveForDate(row.isoDate, fallbackScaleCode)
        val range = shift.shiftPeriod?.scheduleRange ?: return emptyList()
        return Regex("""\d{2}:\d{2}""").findAll(range).map { it.value }.toList()
    }

    /**
     * Sugere quais slots (1..4) provavelmente estão faltando em uma linha "Ímpar",
     * comparando a(s) marcação(ões) registrada(s) com a escala esperada do dia.
     */
    fun suggestMissingSlots(
        row: JustificationRow,
        document: JustificationDocument
    ): List<Int> {
        val expected = expectedScheduleTimes(row, document)
        val totalSlots = maxOf(expected.size, row.registeredPunches.size + 1).coerceIn(2, 8)
        if (expected.isEmpty() || row.registeredPunches.isEmpty()) {
            return listOf(1)
        }

        val matchedIndices = mutableSetOf<Int>()
        for (punch in row.registeredPunches) {
            val punchMin = parseMinutes(punch) ?: continue
            var bestIdx = -1
            var bestDiff = Int.MAX_VALUE
            expected.forEachIndexed { idx, exp ->
                if (idx !in matchedIndices) {
                    val expMin = parseMinutes(exp) ?: return@forEachIndexed
                    val diff = kotlin.math.abs(punchMin - expMin)
                    if (diff < bestDiff) {
                        bestDiff = diff
                        bestIdx = idx
                    }
                }
            }
            if (bestIdx >= 0) matchedIndices.add(bestIdx)
        }

        val missing = (0 until totalSlots).filter { it !in matchedIndices }.map { it + 1 }
        return missing.ifEmpty { listOf(row.registeredPunches.size + 1) }
    }

    fun quickReasonPresets(type: JustificationType): List<String> {
        return when (type) {
            JustificationType.CREDITO -> listOf(
                "Demanda extra de atendimento / aula",
                "Alteração pontual de horário autorizada",
                "Apoio a atividade / evento da unidade"
            )
            JustificationType.DEBITO -> listOf(
                "Alteração pontual de horário",
                "Atraso / saída antecipada a compensar",
                "Carta de compensação"
            )
            JustificationType.IMPAR -> listOf(
                "Esquecimento de registro no ponto",
                "Serviço externo / falha no relógio",
                "Ajuste de marcação conforme escala"
            )
            JustificationType.FALTA -> listOf(
                "Carta de compensação de banco de horas",
                "Atestado médico",
                "Folga autorizada pela coordenação"
            )
            JustificationType.NONE -> emptyList()
        }
    }

    private fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }
}
