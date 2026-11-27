package br.com.pontosync.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs

enum class CompensationStatus {
    PENDING,
    APPROVED,
    APPLIED_IN_TIMECARD
}

/**
 * Períodos oficiais de trabalho extraídos das escalas P0032 (16h) e P1383 (30h).
 */
enum class ScaleShiftPeriod(
    val title: String,
    val scheduleRange: String,
    val minutes: Int,
    val horarioCode: String
) {
    TARDE(
        title = "Tarde",
        scheduleRange = "13:30 às 17:30",
        minutes = 240, // 04:00
        horarioCode = "11395"
    ),
    NOITE(
        title = "Noite",
        scheduleRange = "18:30 às 22:26",
        minutes = 236, // 03:56
        horarioCode = "17813"
    ),
    SEXTA(
        title = "Sexta-feira",
        scheduleRange = "16:15 às 18:45 / 19:00 às 22:26",
        minutes = 356, // 05:56
        horarioCode = "3364"
    ),
    INTEGRAL(
        title = "Tarde + Noite",
        scheduleRange = "13:30 às 17:30 / 18:30 às 22:26",
        minutes = 476, // 07:56
        horarioCode = "20033"
    );

    val formattedDuration: String
        get() = DurationFormatter.formatUnsignedMinutes(minutes)
}

/**
 * Representa a carga horária e o horário fixo da escala para um dia específico da semana.
 */
data class DailyScaleShift(
    val dayOfWeek: DayOfWeek,
    val dayNamePt: String,
    val shortDayPt: String,
    val shiftPeriod: ScaleShiftPeriod?,
    val offReason: String? = null
) {
    val isWorkDay: Boolean
        get() = shiftPeriod != null

    val workloadMinutes: Int
        get() = shiftPeriod?.minutes ?: 0

    val formattedWorkload: String
        get() = DurationFormatter.formatUnsignedMinutes(workloadMinutes)

    val scheduleDescription: String
        get() = shiftPeriod?.let { "${ dayNamePt } (${it.scheduleRange})" }
            ?: "${dayNamePt} (${offReason ?: "Sem expediente"})"
}

/**
 * Resolve deterministicamente a carga horária fixa de cada dia da semana conforme a escala ativa:
 * - P1383 (30h): Seg 07:56, Ter 07:56, Qua 03:56, Qui 04:00, Sex 05:56 (Sáb COM / Dom DSR)
 * - P0032 (16h): Seg COM, Ter 03:56, Qua 03:56, Qui 04:00, Sex 03:56 (Sáb COM / Dom DSR)
 */
object FixedScaleWeekdayResolver {

    fun resolveForDate(isoDate: String, scaleCode: String = "P1383"): DailyScaleShift {
        val dow = runCatching { LocalDate.parse(isoDate).dayOfWeek }.getOrDefault(DayOfWeek.TUESDAY)
        return resolveForDayOfWeek(dow, scaleCode)
    }

    fun resolveForDayOfWeek(dayOfWeek: DayOfWeek, scaleCode: String = "P1383"): DailyScaleShift {
        val isP0032 = scaleCode.uppercase().contains("P0032")
        return when (dayOfWeek) {
            DayOfWeek.MONDAY -> if (isP0032) {
                DailyScaleShift(dayOfWeek, "Segunda-feira", "Seg", null, "Compensado (COM)")
            } else {
                DailyScaleShift(dayOfWeek, "Segunda-feira", "Seg", ScaleShiftPeriod.INTEGRAL)
            }
            DayOfWeek.TUESDAY -> if (isP0032) {
                DailyScaleShift(dayOfWeek, "Terça-feira", "Ter", ScaleShiftPeriod.NOITE)
            } else {
                DailyScaleShift(dayOfWeek, "Terça-feira", "Ter", ScaleShiftPeriod.INTEGRAL)
            }
            DayOfWeek.WEDNESDAY -> DailyScaleShift(dayOfWeek, "Quarta-feira", "Qua", ScaleShiftPeriod.NOITE)
            DayOfWeek.THURSDAY -> DailyScaleShift(dayOfWeek, "Quinta-feira", "Qui", ScaleShiftPeriod.TARDE)
            DayOfWeek.FRIDAY -> if (isP0032) {
                DailyScaleShift(dayOfWeek, "Sexta-feira", "Sex", ScaleShiftPeriod.NOITE)
            } else {
                DailyScaleShift(dayOfWeek, "Sexta-feira", "Sex", ScaleShiftPeriod.SEXTA)
            }
            DayOfWeek.SATURDAY -> DailyScaleShift(dayOfWeek, "Sábado", "Sáb", null, "Compensado (COM)")
            DayOfWeek.SUNDAY -> DailyScaleShift(dayOfWeek, "Domingo", "Dom", null, "Descanso (DSR)")
        }
    }

    fun weeklyWorkDaysSummary(scaleCode: String = "P1383"): List<DailyScaleShift> {
        return listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY
        ).map { resolveForDayOfWeek(it, scaleCode) }
    }
}

data class CompensationRequest(
    val id: Long = 0L,
    val targetDate: String, // YYYY-MM-DD
    val requestedMinutes: Int,
    val justification: String,
    val coordinatorEmail: String = "",
    val status: CompensationStatus = CompensationStatus.PENDING,
    val createdAtEpochMillis: Long = 0L
)

data class MonthBalanceSummary(
    val referenceYearMonth: String, // YYYY-MM
    val scaleLabel: String,
    val normalMinutesV003: Int,
    val overtimeCreditMinutesV154: Int,
    val nightAdditionalMinutesV171: Int,
    val delayDebitMinutesD036: Int,
    val compensatedMinutesC502: Int,
    val netBalanceMinutes: Int
) {
    val formattedNetBalance: String
        get() = DurationFormatter.formatSignedMinutes(netBalanceMinutes)
}

data class OverallBalanceReport(
    val months: List<MonthBalanceSummary>,
    val totalNormalMinutesV003: Int,
    val totalCreditMinutesV154: Int,
    val totalNightMinutesV171: Int,
    val totalDelayMinutesD036: Int,
    val totalCompensatedMinutesC502: Int,
    val totalNetSheetMinutes: Int,
    val plannedCompensationMinutes: Int,
    val availableMinutesToSchedule: Int
) {
    val formattedAvailableBalance: String
        get() = DurationFormatter.formatSignedMinutes(availableMinutesToSchedule)

    val formattedNetSheetBalance: String
        get() = DurationFormatter.formatSignedMinutes(totalNetSheetMinutes)
}

object DurationFormatter {
    fun formatSignedMinutes(totalMinutes: Int): String {
        val sign = when {
            totalMinutes > 0 -> "+"
            totalMinutes < 0 -> "-"
            else -> ""
        }
        val absMinutes = abs(totalMinutes)
        val h = absMinutes / 60
        val m = absMinutes % 60
        return "%s%02d:%02d".format(sign, h, m)
    }

    fun formatUnsignedMinutes(totalMinutes: Int): String {
        val absMinutes = abs(totalMinutes)
        val h = absMinutes / 60
        val m = absMinutes % 60
        return "%02d:%02d".format(h, m)
    }
}
