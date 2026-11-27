package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.CompensationStatus
import br.com.pontosync.domain.model.MonthBalanceSummary
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.VerbaCode

class CalculateHourBalanceUseCase {

    operator fun invoke(
        sheets: List<TimeCardSheet>,
        compensations: List<CompensationRequest>
    ): OverallBalanceReport {
        val sortedSheets = sheets.sortedBy { it.referenceYearMonth }

        val monthSummaries = sortedSheets.map { sheet ->
            val v003 = sheet.minutesForVerba(VerbaCode.V003)
            val v154 = sheet.minutesForVerba(VerbaCode.V154)
            val v171 = sheet.minutesForVerba(VerbaCode.V171)
            val d036 = sheet.minutesForVerba(VerbaCode.D036)
            val c502 = sheet.minutesForVerba(VerbaCode.C502)
            val net = v154 - d036 - c502

            val scaleCode = sheet.schedules.firstOrNull()?.scaleCode ?: "P0032"
            val scaleLabel = "$scaleCode (${sheet.employee.weeklyContractHours}h)"

            MonthBalanceSummary(
                referenceYearMonth = sheet.referenceYearMonth,
                scaleLabel = scaleLabel,
                normalMinutesV003 = v003,
                overtimeCreditMinutesV154 = v154,
                nightAdditionalMinutesV171 = v171,
                delayDebitMinutesD036 = d036,
                compensatedMinutesC502 = c502,
                netBalanceMinutes = net
            )
        }

        val totalV003 = monthSummaries.sumOf { it.normalMinutesV003 }
        val totalV154 = monthSummaries.sumOf { it.overtimeCreditMinutesV154 }
        val totalV171 = monthSummaries.sumOf { it.nightAdditionalMinutesV171 }
        val totalD036 = monthSummaries.sumOf { it.delayDebitMinutesD036 }
        val totalC502 = monthSummaries.sumOf { it.compensatedMinutesC502 }
        val totalNetSheet = monthSummaries.sumOf { it.netBalanceMinutes }

        val plannedCompensationMinutes = compensations
            .filter { it.status == CompensationStatus.PENDING || it.status == CompensationStatus.APPROVED }
            .sumOf { it.requestedMinutes }

        val availableMinutes = totalNetSheet - plannedCompensationMinutes

        return OverallBalanceReport(
            months = monthSummaries,
            totalNormalMinutesV003 = totalV003,
            totalCreditMinutesV154 = totalV154,
            totalNightMinutesV171 = totalV171,
            totalDelayMinutesD036 = totalD036,
            totalCompensatedMinutesC502 = totalC502,
            totalNetSheetMinutes = totalNetSheet,
            plannedCompensationMinutes = plannedCompensationMinutes,
            availableMinutesToSchedule = availableMinutes
        )
    }
}
