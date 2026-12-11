package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.DailyPunchTrackingSummary
import br.com.pontosync.domain.model.FixedScaleWeekdayResolver
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.NextPunchReminder
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.PunchSlotLabel
import br.com.pontosync.domain.model.ScheduledPunchSlot
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.abs

/**
 * Motor determinístico puro para:
 * 1. Cruzar os horários previstos da escala do dia com os comprovantes já coletados.
 * 2. Calcular o próximo lembrete de marcação de ponto considerando antecedência,
 *    finais de semana (COM/DSR), feriados, folgas compensatórias e batidas já coletadas.
 */
class ComputeNextPunchReminderUseCase {

    fun expectedSlotsForDate(
        date: LocalDate,
        scaleCode: String = PunchReminderConfig.DEFAULT_SCALE_CODE
    ): List<ScheduledPunchSlot> {
        val shift = FixedScaleWeekdayResolver.resolveForDayOfWeek(date.dayOfWeek, scaleCode)
        val range = shift.shiftPeriod?.scheduleRange ?: return emptyList()
        val times = TIME_REGEX.findAll(range).map { it.value }.toList()
        val labels = resolveSlotLabels(times.size)

        return times.mapIndexed { idx, timeStr ->
            ScheduledPunchSlot(
                slotIndex = idx + 1,
                label = labels.getOrElse(idx) { PunchSlotLabel.EXTRA },
                expectedTime = timeStr
            )
        }
    }

    fun buildDailyTracking(
        date: LocalDate,
        receiptsForDate: List<PunchReceipt>,
        scaleCode: String = PunchReminderConfig.DEFAULT_SCALE_CODE,
        holiday: Holiday? = null,
        scheduledCompensation: CompensationRequest? = null
    ): DailyPunchTrackingSummary {
        val shift = FixedScaleWeekdayResolver.resolveForDayOfWeek(date.dayOfWeek, scaleCode)
        val sortedReceipts = receiptsForDate.sortedWith(compareBy({ it.time }, { it.nsr }))

        val effectiveOffReason = when {
            holiday != null -> "Feriado (${holiday.name})"
            scheduledCompensation != null -> "Compensação agendada"
            !shift.isWorkDay -> shift.offReason ?: "Sem expediente"
            else -> null
        }
        val effectiveWorkDay = effectiveOffReason == null

        val rawSlots = if (effectiveWorkDay) {
            expectedSlotsForDate(date, scaleCode)
        } else {
            emptyList()
        }

        // Casa cada comprovante coletado com o horário previsto mais próximo (janela de até 120 min)
        val matchedReceiptNsrs = mutableSetOf<String>()
        val slotAssignments = mutableMapOf<Int, PunchReceipt>()

        if (rawSlots.isNotEmpty() && sortedReceipts.isNotEmpty()) {
            val candidatePairs = mutableListOf<Triple<Int, PunchReceipt, Int>>()
            for (slot in rawSlots) {
                val slotMin = parseMinutes(slot.expectedTime) ?: continue
                for (receipt in sortedReceipts) {
                    val recMin = parseMinutes(receipt.time) ?: continue
                    val diff = abs(recMin - slotMin)
                    if (diff <= MAX_SLOT_MATCH_WINDOW_MINUTES) {
                        candidatePairs.add(Triple(slot.slotIndex, receipt, diff))
                    }
                }
            }
            candidatePairs.sortBy { it.third }
            for ((slotIdx, receipt, _) in candidatePairs) {
                if (slotIdx !in slotAssignments && receipt.nsr !in matchedReceiptNsrs) {
                    slotAssignments[slotIdx] = receipt
                    matchedReceiptNsrs.add(receipt.nsr)
                }
            }
        }

        val resolvedSlots = rawSlots.map { slot ->
            slot.copy(matchedReceipt = slotAssignments[slot.slotIndex])
        }
        val extraReceipts = sortedReceipts.filter { it.nsr !in matchedReceiptNsrs }

        val punchMinutes = sortedReceipts.mapNotNull { parseMinutes(it.time) }.sorted()
        val isOdd = punchMinutes.size % 2 == 1
        val workedMinutes = if (punchMinutes.size >= 2 && !isOdd) {
            var total = 0
            var i = 0
            while (i + 1 < punchMinutes.size) {
                total += (punchMinutes[i + 1] - punchMinutes[i]).coerceAtLeast(0)
                i += 2
            }
            total
        } else {
            null
        }

        val expectedWorkload = if (effectiveWorkDay) shift.workloadMinutes else 0
        val deltaMinutes = workedMinutes?.let { it - expectedWorkload }

        return DailyPunchTrackingSummary(
            isoDate = date.toString(),
            dayNamePt = shift.dayNamePt,
            isWorkDay = effectiveWorkDay,
            offReason = effectiveOffReason,
            expectedWorkloadMinutes = expectedWorkload,
            slots = resolvedSlots,
            receipts = sortedReceipts,
            extraReceipts = extraReceipts,
            workedMinutes = workedMinutes,
            deltaMinutes = deltaMinutes,
            isOddPunchCount = isOdd
        )
    }

    /**
     * Encontra o próximo alerta futuro (nos próximos 14 dias) a partir de [now].
     * Pula automaticamente dias sem expediente, feriados (se skipHolidays=true),
     * dias de compensação agendada (se skipCompensations=true) e slots que já possuem comprovante.
     */
    fun computeNextReminder(
        now: LocalDateTime,
        config: PunchReminderConfig,
        collectedReceipts: List<PunchReceipt> = emptyList(),
        holidaysByIsoDate: Map<String, Holiday> = emptyMap(),
        compensationsByIsoDate: Map<String, CompensationRequest> = emptyMap()
    ): NextPunchReminder? {
        if (!config.enabled) return null

        val receiptsByDate = collectedReceipts.groupBy { it.isoDate }
        val leadMinutes = config.leadMinutes.coerceIn(0, 60)

        for (dayOffset in 0L..MAX_LOOKAHEAD_DAYS) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset)
            val isoDate = candidateDate.toString()

            val holiday = if (config.skipHolidays) holidaysByIsoDate[isoDate] else null
            val compensation = if (config.skipCompensations) compensationsByIsoDate[isoDate] else null
            if (holiday != null || compensation != null) continue

            val tracking = buildDailyTracking(
                date = candidateDate,
                receiptsForDate = receiptsByDate[isoDate].orEmpty(),
                scaleCode = config.scaleCode,
                holiday = null,
                scheduledCompensation = null
            )
            if (!tracking.isWorkDay) continue

            for (slot in tracking.slots) {
                if (slot.isCollected) continue
                val expectedTime = parseLocalTime(slot.expectedTime) ?: continue
                val expectedDateTime = LocalDateTime.of(candidateDate, expectedTime)
                val triggerDateTime = expectedDateTime.minusMinutes(leadMinutes.toLong())

                // Dispara se o horário de alerta ainda está no futuro (ou se estamos dentro da janela antes da batida)
                val effectiveTrigger = when {
                    triggerDateTime.isAfter(now) -> triggerDateTime
                    expectedDateTime.isAfter(now) -> expectedDateTime
                    else -> null
                }

                if (effectiveTrigger != null) {
                    return NextPunchReminder(
                        triggerDateTime = effectiveTrigger,
                        expectedPunchDate = candidateDate,
                        expectedPunchTime = expectedTime,
                        slotIndex = slot.slotIndex,
                        slotLabel = slot.label,
                        leadMinutes = leadMinutes
                    )
                }
            }
        }
        return null
    }

    private fun resolveSlotLabels(count: Int): List<PunchSlotLabel> = when (count) {
        2 -> listOf(PunchSlotLabel.ENTRADA, PunchSlotLabel.SAIDA)
        4 -> listOf(
            PunchSlotLabel.ENTRADA,
            PunchSlotLabel.SAIDA_INTERVALO,
            PunchSlotLabel.RETORNO_INTERVALO,
            PunchSlotLabel.SAIDA
        )
        else -> List(count) { idx ->
            when (idx) {
                0 -> PunchSlotLabel.ENTRADA
                count - 1 -> PunchSlotLabel.SAIDA
                else -> PunchSlotLabel.EXTRA
            }
        }
    }

    private fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun parseLocalTime(hhmm: String): LocalTime? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h, m) }.getOrNull()
    }

    companion object {
        private val TIME_REGEX = Regex("""\d{2}:\d{2}""")
        private const val MAX_SLOT_MATCH_WINDOW_MINUTES = 120
        private const val MAX_LOOKAHEAD_DAYS = 14L
    }
}
