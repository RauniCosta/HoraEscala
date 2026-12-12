package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.DebitIncidentItem
import br.com.pontosync.domain.model.DetectedMonthDeviation
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.MonthForecastSummary
import br.com.pontosync.domain.model.PreJustificationDraft
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.TimeCardSheet
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/**
 * Caso de uso integrador puro que conecta:
 * 1. Comprovantes coletados (Ponto) -> Desvios do mês -> Pré-justificativas (Justificar).
 * 2. Comprovantes coletados -> Previsão mensal do Banco -> Homologação ao importar Espelho de Ponto (Banco).
 * 3. Desvios / Justificativas -> Faltas e atrasos > 15 min para a Carta Modelo 3 (Cartas).
 */
class BuildPreJustificationsAndForecastUseCase(
    private val computeTrackingUseCase: ComputeNextPunchReminderUseCase = ComputeNextPunchReminderUseCase()
) {

    /**
     * Detecta os desvios do mês informado (Crédito > 10m, Débito < -10m, Ímpar, Falta passada)
     * com base nos comprovantes coletados e associa qualquer pré-justificativa já salva.
     */
    fun detectMonthDeviations(
        yearMonth: YearMonth,
        today: LocalDate,
        receipts: List<PunchReceipt>,
        draftsByIsoDate: Map<String, PreJustificationDraft>,
        scaleCode: String = PunchReminderConfig.DEFAULT_SCALE_CODE,
        holidaysByIsoDate: Map<String, Holiday> = emptyMap(),
        compensationsByIsoDate: Map<String, CompensationRequest> = emptyMap()
    ): List<DetectedMonthDeviation> {
        val ymPrefix = yearMonth.toString()
        val monthReceiptsByDate = receipts
            .filter { it.isoDate.startsWith(ymPrefix) }
            .groupBy { it.isoDate }

        val firstReceiptDate = monthReceiptsByDate.keys
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .minOrNull()

        val lastDayToInspect = minOf(yearMonth.atEndOfMonth(), today)
        val deviations = mutableListOf<DetectedMonthDeviation>()

        var cursor = yearMonth.atDay(1)
        while (!cursor.isAfter(lastDayToInspect)) {
            val iso = cursor.toString()
            val dayReceipts = monthReceiptsByDate[iso].orEmpty()
            val tracking = computeTrackingUseCase.buildDailyTracking(
                date = cursor,
                receiptsForDate = dayReceipts,
                scaleCode = scaleCode,
                holiday = holidaysByIsoDate[iso],
                scheduledCompensation = compensationsByIsoDate[iso]
            )
            val draft = draftsByIsoDate[iso]
            val dowShort = shortWeekdayPt(cursor.dayOfWeek)

            when {
                tracking.isOddPunchCount -> {
                    deviations.add(
                        DetectedMonthDeviation(
                            isoDate = iso,
                            dayOfWeek = dowShort,
                            registeredPunches = dayReceipts.map { it.time },
                            detectedType = JustificationType.IMPAR,
                            deltaMinutes = -(tracking.expectedWorkloadMinutes),
                            draft = draft
                        )
                    )
                }
                dayReceipts.isNotEmpty() && tracking.deltaMinutes != null -> {
                    val delta = tracking.deltaMinutes
                    if (delta > JustificationRulesEngine.DAILY_BALANCE_TOLERANCE_MINUTES) {
                        deviations.add(
                            DetectedMonthDeviation(
                                isoDate = iso,
                                dayOfWeek = dowShort,
                                registeredPunches = dayReceipts.map { it.time },
                                detectedType = JustificationType.CREDITO,
                                deltaMinutes = delta,
                                draft = draft
                            )
                        )
                    } else if (delta < -JustificationRulesEngine.DAILY_BALANCE_TOLERANCE_MINUTES) {
                        deviations.add(
                            DetectedMonthDeviation(
                                isoDate = iso,
                                dayOfWeek = dowShort,
                                registeredPunches = dayReceipts.map { it.time },
                                detectedType = JustificationType.DEBITO,
                                deltaMinutes = delta,
                                draft = draft
                            )
                        )
                    }
                }
                // Detecta Falta em dia útil estritamente anterior a hoje, apenas se já houver comprovantes no mês (evita poluir meses vazios)
                dayReceipts.isEmpty() &&
                    tracking.isWorkDay &&
                    cursor.isBefore(today) &&
                    firstReceiptDate != null &&
                    !cursor.isBefore(firstReceiptDate) -> {
                    deviations.add(
                        DetectedMonthDeviation(
                            isoDate = iso,
                            dayOfWeek = dowShort,
                            registeredPunches = emptyList(),
                            detectedType = JustificationType.FALTA,
                            deltaMinutes = -tracking.expectedWorkloadMinutes,
                            draft = draft
                        )
                    )
                }
            }

            cursor = cursor.plusDays(1)
        }

        // Também preserva qualquer pré-justificativa manual do mês que não caiu nos filtros acima
        val existingDates = deviations.map { it.isoDate }.toSet()
        draftsByIsoDate.values
            .filter { it.isoDate.startsWith(ymPrefix) && it.hasAnyContent && it.isoDate !in existingDates }
            .forEach { manualDraft ->
                val date = runCatching { LocalDate.parse(manualDraft.isoDate) }.getOrNull()
                deviations.add(
                    DetectedMonthDeviation(
                        isoDate = manualDraft.isoDate,
                        dayOfWeek = date?.let { shortWeekdayPt(it.dayOfWeek) }.orEmpty(),
                        registeredPunches = monthReceiptsByDate[manualDraft.isoDate].orEmpty().map { it.time },
                        detectedType = manualDraft.expectedType.takeIf { it != JustificationType.NONE }
                            ?: JustificationType.CREDITO,
                        deltaMinutes = 0,
                        draft = manualDraft
                    )
                )
            }

        return deviations.sortedBy { it.isoDate }
    }

    /**
     * Pré-preenche um documento oficial RVE0202R com todas as pré-justificativas salvas
     * para as datas correspondentes. Retorna o documento enriquecido e a quantidade de linhas preenchidas.
     */
    fun applyDraftsToJustificationDocument(
        document: JustificationDocument,
        draftsByIsoDate: Map<String, PreJustificationDraft>
    ): Pair<JustificationDocument, Int> {
        var appliedCount = 0
        val mergedRows = document.rows.map { row ->
            val draft = draftsByIsoDate[row.isoDate]
            if (draft != null && draft.hasAnyContent && row.type != JustificationType.NONE) {
                val mergedReason = row.reason.ifBlank { draft.reason }
                val mergedBalanceReason = row.balanceReason.ifBlank { draft.balanceReason }
                val mergedMissing = if (row.type == JustificationType.IMPAR && draft.missingPunches.isNotEmpty()) {
                    val base = row.missingPunches.toMutableMap()
                    draft.missingPunches.forEach { (slot, value) ->
                        if (value.isNotBlank()) base[slot] = value
                    }
                    base
                } else {
                    row.missingPunches
                }
                if (mergedReason.isNotBlank() || mergedBalanceReason.isNotBlank() ||
                    mergedMissing.values.any { it.isNotBlank() }
                ) {
                    appliedCount++
                }
                row.copy(
                    reason = mergedReason,
                    balanceReason = mergedBalanceReason,
                    missingPunches = mergedMissing
                )
            } else {
                row
            }
        }
        return document.copy(rows = mergedRows) to appliedCount
    }

    /**
     * Calcula a previsão mensal de Banco de Horas por competência com comprovantes coletados
     * e cruza com os Espelhos de Ponto já homologados (evitando dupla contagem).
     */
    fun buildMonthlyForecasts(
        receipts: List<PunchReceipt>,
        homologatedSheets: List<TimeCardSheet>,
        scaleCode: String = PunchReminderConfig.DEFAULT_SCALE_CODE,
        holidaysByIsoDate: Map<String, Holiday> = emptyMap(),
        compensationsByIsoDate: Map<String, CompensationRequest> = emptyMap(),
        calculateBalanceUseCase: CalculateHourBalanceUseCase = CalculateHourBalanceUseCase()
    ): List<MonthForecastSummary> {
        if (receipts.isEmpty()) return emptyList()

        val homologatedByMonth = calculateBalanceUseCase(homologatedSheets, emptyList())
            .months
            .associateBy { it.referenceYearMonth }

        return receipts
            .groupBy { it.referenceYearMonth }
            .filterKeys { it.length == 7 }
            .entries
            .sortedByDescending { it.key }
            .map { (yearMonth, monthReceipts) ->
                val byDate = monthReceipts.groupBy { it.isoDate }
                var creditMinutes = 0
                var debitMinutes = 0

                for ((iso, dayReceipts) in byDate) {
                    val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: continue
                    val tracking = computeTrackingUseCase.buildDailyTracking(
                        date = date,
                        receiptsForDate = dayReceipts,
                        scaleCode = scaleCode,
                        holiday = holidaysByIsoDate[iso],
                        scheduledCompensation = compensationsByIsoDate[iso]
                    )
                    val delta = tracking.deltaMinutes ?: continue
                    if (delta > JustificationRulesEngine.DAILY_BALANCE_TOLERANCE_MINUTES) {
                        creditMinutes += delta
                    } else if (delta < -JustificationRulesEngine.DAILY_BALANCE_TOLERANCE_MINUTES) {
                        debitMinutes += abs(delta)
                    }
                }

                val homologated = homologatedByMonth[yearMonth]
                MonthForecastSummary(
                    referenceYearMonth = yearMonth,
                    scaleCode = scaleCode,
                    receiptsCount = monthReceipts.size,
                    daysTracked = byDate.size,
                    estimatedCreditMinutes = creditMinutes,
                    estimatedDebitMinutes = debitMinutes,
                    estimatedNetMinutes = creditMinutes - debitMinutes,
                    isHomologated = homologated != null,
                    homologatedNetMinutes = homologated?.netBalanceMinutes
                )
            }
    }

    /**
     * Extrai faltas e atrasos superiores a 15 minutos a partir de um documento RVE0202R
     * ou dos desvios detectados no mês, prontos para a Carta Modelo 3.
     */
    fun extractDebitIncidentsForModel3(
        document: JustificationDocument? = null,
        fillDate: LocalDate = LocalDate.now(),
        deviations: List<DetectedMonthDeviation> = emptyList()
    ): List<DebitIncidentItem> {
        val fromDoc = document?.rows
            ?.filter { row ->
                when (row.type) {
                    JustificationType.FALTA -> {
                        val rowDate = runCatching { LocalDate.parse(row.isoDate) }.getOrNull()
                        rowDate != null && rowDate.isBefore(fillDate)
                    }
                    JustificationType.DEBITO -> {
                        val mins = parseSignedBalanceMinutes(row.dayBalance)
                        mins != null && mins < -MODEL3_DELAY_THRESHOLD_MINUTES
                    }
                    else -> false
                }
            }
            ?.mapNotNull { row ->
                val mins = abs(parseSignedBalanceMinutes(row.dayBalance) ?: 0)
                if (mins == 0) return@mapNotNull null
                DebitIncidentItem(
                    isoDate = row.isoDate,
                    durationMinutes = mins,
                    kindLabel = if (row.type == JustificationType.FALTA) "falta" else "atraso"
                )
            }.orEmpty()

        if (fromDoc.isNotEmpty()) {
            return fromDoc.sortedBy { it.isoDate }
        }

        return deviations
            .filter { dev ->
                dev.detectedType == JustificationType.FALTA ||
                    (dev.detectedType == JustificationType.DEBITO && abs(dev.deltaMinutes) > MODEL3_DELAY_THRESHOLD_MINUTES)
            }
            .mapNotNull { dev ->
                val mins = abs(dev.deltaMinutes)
                if (mins == 0) return@mapNotNull null
                DebitIncidentItem(
                    isoDate = dev.isoDate,
                    durationMinutes = mins,
                    kindLabel = if (dev.detectedType == JustificationType.FALTA) "falta" else "atraso"
                )
            }
            .sortedBy { it.isoDate }
    }

    private fun parseSignedBalanceMinutes(raw: String): Int? {
        val clean = raw.trim()
        val negative = clean.startsWith("-")
        val unsigned = clean.removePrefix("-").removePrefix("+")
        val parts = unsigned.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val total = h * 60 + m
        return if (negative) -total else total
    }

    private fun shortWeekdayPt(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "SEG"
        DayOfWeek.TUESDAY -> "TER"
        DayOfWeek.WEDNESDAY -> "QUA"
        DayOfWeek.THURSDAY -> "QUI"
        DayOfWeek.FRIDAY -> "SEX"
        DayOfWeek.SATURDAY -> "SAB"
        DayOfWeek.SUNDAY -> "DOM"
    }

    companion object {
        const val MODEL3_DELAY_THRESHOLD_MINUTES = 15
    }
}
