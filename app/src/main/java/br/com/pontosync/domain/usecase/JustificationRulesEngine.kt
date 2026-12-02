package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.FixedScaleWeekdayResolver
import br.com.pontosync.domain.model.ImparBalanceEvaluation
import br.com.pontosync.domain.model.ImparBalanceImpact
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationFortnight
import br.com.pontosync.domain.model.JustificationRow
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.JustificationValidationSummary
import java.time.LocalDate

/**
 * Motor determinístico das regras de preenchimento da Justificativa de Ponto (RH / RVE0202R):
 * - Quinzenas: na 2ª quinzena, dias até o corte salvo da 1ª quinzena são ignorados para não travar o fluxo.
 * - Crédito / Débito: obrigatório preencher Motivo.
 * - Ímpar: obrigatório preencher Motivo + marcação(ões) faltante(s) válida(s) (HH:MM) completando
 *          pares de batidas; caso o total trabalhado resultante gere Crédito ou Débito além da
 *          tolerância diária (10 min CLT), também é obrigatório justificar o motivo desse saldo.
 * - Falta: obrigatório preencher Motivo apenas se a data for anterior à data do preenchimento;
 *          se for na data atual ou futura, não deve ser justificada.
 */
object JustificationRulesEngine {

    const val DAILY_BALANCE_TOLERANCE_MINUTES = 10

    private val validTimeRegex = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

    fun isValidTimeFormat(value: String): Boolean = validTimeRegex.matches(value.trim())

    fun isCoveredByFirstFortnight(
        row: JustificationRow,
        fortnight: JustificationFortnight,
        firstFortnightCutoff: LocalDate?
    ): Boolean {
        if (fortnight != JustificationFortnight.SECOND || firstFortnightCutoff == null) return false
        if (row.type == JustificationType.NONE) return false
        val rowDate = parseIsoDate(row.isoDate) ?: return false
        return !rowDate.isAfter(firstFortnightCutoff)
    }

    fun requiresJustification(
        row: JustificationRow,
        fillDate: LocalDate,
        fortnight: JustificationFortnight = JustificationFortnight.FIRST,
        firstFortnightCutoff: LocalDate? = null
    ): Boolean {
        if (isCoveredByFirstFortnight(row, fortnight, firstFortnightCutoff)) return false
        val rowDate = parseIsoDate(row.isoDate)
        return when (row.type) {
            JustificationType.CREDITO,
            JustificationType.DEBITO,
            JustificationType.IMPAR -> rowDate == null || !rowDate.isAfter(fillDate)
            JustificationType.FALTA -> rowDate != null && rowDate.isBefore(fillDate)
            JustificationType.NONE -> false
        }
    }

    fun isFutureAbsence(
        row: JustificationRow,
        fillDate: LocalDate,
        fortnight: JustificationFortnight = JustificationFortnight.FIRST,
        firstFortnightCutoff: LocalDate? = null
    ): Boolean {
        if (row.type != JustificationType.FALTA) return false
        if (isCoveredByFirstFortnight(row, fortnight, firstFortnightCutoff)) return false
        val rowDate = parseIsoDate(row.isoDate) ?: return false
        return !rowDate.isBefore(fillDate)
    }

    /**
     * Avalia se as marcações registradas + marcações faltantes preenchidas em uma linha "Ímpar"
     * formam pares completos e se geram Crédito (> +10 min) ou Débito (< -10 min) frente à escala.
     */
    fun evaluateImparResultingBalance(
        row: JustificationRow,
        document: JustificationDocument? = null,
        fallbackScaleCode: String = "P1383"
    ): ImparBalanceEvaluation {
        val registeredMinutes = row.registeredPunches.mapNotNull(::parseMinutes)
        val filledMissingMinutes = row.missingPunches.values
            .map { it.trim() }
            .filter { isValidTimeFormat(it) }
            .mapNotNull(::parseMinutes)

        val combined = (registeredMinutes + filledMissingMinutes).sorted()
        val totalCount = combined.size
        val isEven = totalCount >= 2 && totalCount % 2 == 0
        if (!isEven) {
            return ImparBalanceEvaluation(
                totalPunchCount = totalCount,
                isPunchCountEven = false,
                workedMinutes = null,
                expectedMinutes = null,
                deltaMinutes = null,
                impact = ImparBalanceImpact.NONE
            )
        }

        val workedMinutes = sumIntervalMinutes(combined)
        val expectedTimes = if (document != null) {
            expectedScheduleTimes(row, document, fallbackScaleCode)
        } else {
            expectedScheduleTimesFallback(row, fallbackScaleCode)
        }
        val expectedParsed = expectedTimes.mapNotNull(::parseMinutes).sorted()
        val expectedMinutes = if (expectedParsed.size >= 2 && expectedParsed.size % 2 == 0) {
            sumIntervalMinutes(expectedParsed)
        } else {
            0
        }

        val delta = workedMinutes - expectedMinutes
        val impact = when {
            delta > DAILY_BALANCE_TOLERANCE_MINUTES -> ImparBalanceImpact.CREDITO
            delta < -DAILY_BALANCE_TOLERANCE_MINUTES -> ImparBalanceImpact.DEBITO
            else -> ImparBalanceImpact.NONE
        }

        return ImparBalanceEvaluation(
            totalPunchCount = totalCount,
            isPunchCountEven = true,
            workedMinutes = workedMinutes,
            expectedMinutes = expectedMinutes,
            deltaMinutes = delta,
            impact = impact
        )
    }

    fun isRowComplete(
        row: JustificationRow,
        fillDate: LocalDate,
        document: JustificationDocument? = null,
        fortnight: JustificationFortnight = JustificationFortnight.FIRST,
        firstFortnightCutoff: LocalDate? = null
    ): Boolean {
        if (!requiresJustification(row, fillDate, fortnight, firstFortnightCutoff)) return true
        val hasReason = row.reason.isNotBlank()
        if (!hasReason) return false

        if (row.type == JustificationType.IMPAR) {
            val nonBlankTimes = row.missingPunches.values.map { it.trim() }.filter { it.isNotEmpty() }
            if (nonBlankTimes.isEmpty() || !nonBlankTimes.all { isValidTimeFormat(it) }) {
                return false
            }
            val evaluation = evaluateImparResultingBalance(row, document)
            if (!evaluation.isPunchCountEven) return false
            if (evaluation.requiresBalanceReason && row.balanceReason.isBlank()) {
                return false
            }
        }
        return true
    }

    /**
     * Monta o texto final gravado na coluna "Motivo" do PDF RVE0202R.
     * Em linhas "Ímpar" cujo saldo resultante gera Crédito ou Débito, concatena ambos os motivos.
     */
    fun buildPdfMotivo(
        row: JustificationRow,
        document: JustificationDocument? = null
    ): String {
        val primary = row.reason.trim()
        if (row.type != JustificationType.IMPAR) return primary

        val evaluation = evaluateImparResultingBalance(row, document)
        val extra = row.balanceReason.trim()
        if (!evaluation.requiresBalanceReason || extra.isEmpty()) return primary

        val impactTag = evaluation.impact.label
        return if (primary.isEmpty()) {
            "$impactTag: $extra"
        } else {
            "$primary | $impactTag: $extra"
        }
    }

    /**
     * Determina o último dia efetivamente justificado na 1ª quinzena para ser salvo e
     * liberar a 2ª quinzena sem pular faltas do próprio dia de preenchimento.
     */
    fun resolveFirstFortnightCutoffDate(
        document: JustificationDocument,
        fillDate: LocalDate
    ): LocalDate {
        val hasIgnoredAbsenceOnFillDate = document.rows.any { row ->
            row.isoDate == fillDate.toString() && row.type == JustificationType.FALTA
        }
        val latestCompleted = document.rows
            .filter { row ->
                requiresJustification(row, fillDate, JustificationFortnight.FIRST, null) &&
                    isRowComplete(row, fillDate, document, JustificationFortnight.FIRST, null)
            }
            .mapNotNull { parseIsoDate(it.isoDate) }
            .maxOrNull()

        val rawCutoff = if (hasIgnoredAbsenceOnFillDate) {
            val dayBefore = fillDate.minusDays(1)
            if (latestCompleted != null && latestCompleted.isBefore(fillDate) && latestCompleted.isAfter(dayBefore)) {
                latestCompleted
            } else {
                dayBefore
            }
        } else {
            if (latestCompleted != null && latestCompleted.isAfter(fillDate)) {
                latestCompleted
            } else {
                fillDate
            }
        }

        val start = document.periodStartDate
        val end = document.periodEndDate
        return when {
            start != null && rawCutoff.isBefore(start) -> start
            end != null && rawCutoff.isAfter(end) -> end
            else -> rawCutoff
        }
    }

    fun validateDocument(
        document: JustificationDocument,
        fillDate: LocalDate,
        fortnight: JustificationFortnight = JustificationFortnight.FIRST,
        firstFortnightCutoff: LocalDate? = null
    ): JustificationValidationSummary {
        val requiredRows = document.rows.filter {
            requiresJustification(it, fillDate, fortnight, firstFortnightCutoff)
        }
        val completedCount = requiredRows.count {
            isRowComplete(it, fillDate, document, fortnight, firstFortnightCutoff)
        }
        val futureAbsences = document.rows.count {
            isFutureAbsence(it, fillDate, fortnight, firstFortnightCutoff)
        }
        val skippedFirstFortnight = document.rows.count {
            isCoveredByFirstFortnight(it, fortnight, firstFortnightCutoff)
        }
        val pendingCount = requiredRows.size - completedCount

        return JustificationValidationSummary(
            requiredCount = requiredRows.size,
            completedCount = completedCount,
            pendingCount = pendingCount,
            ignoredFutureAbsencesCount = futureAbsences,
            isReadyToExport = requiredRows.isNotEmpty() && pendingCount == 0,
            skippedFirstFortnightCount = skippedFirstFortnight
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
        return expectedScheduleTimesFallback(row, fallbackScaleCode)
    }

    private fun expectedScheduleTimesFallback(
        row: JustificationRow,
        fallbackScaleCode: String
    ): List<String> {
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

    private fun parseIsoDate(isoDate: String): LocalDate? =
        runCatching { LocalDate.parse(isoDate) }.getOrNull()

    private fun sumIntervalMinutes(sortedMinutes: List<Int>): Int {
        var total = 0
        var i = 0
        while (i + 1 < sortedMinutes.size) {
            total += (sortedMinutes[i + 1] - sortedMinutes[i]).coerceAtLeast(0)
            i += 2
        }
        return total
    }

    private fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }
}
