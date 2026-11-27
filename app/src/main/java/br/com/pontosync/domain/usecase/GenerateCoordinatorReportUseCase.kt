package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.OverallBalanceReport
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class CoordinatorSharePayload(
    val recipientEmail: String,
    val subject: String,
    val body: String
)

class GenerateCoordinatorReportUseCase {

    operator fun invoke(
        employeeName: String,
        role: String,
        balanceReport: OverallBalanceReport,
        requests: List<CompensationRequest>,
        coordinatorEmail: String = ""
    ): CoordinatorSharePayload {
        val subject = "Compensação de Horas - $employeeName"
        val totalRequestedMinutes = requests.sumOf { it.requestedMinutes }

        val body = buildString {
            appendLine("Olá, Coordenação,")
            appendLine()
            appendLine("Informo os dias selecionados para compensação de banco de horas conforme a escala:")
            appendLine()
            appendLine("• Colaborador: $employeeName ($role)")
            appendLine("• Carga total compensada: ${DurationFormatter.formatUnsignedMinutes(totalRequestedMinutes)}")
            appendLine()
            appendLine("DIAS SELECIONADOS E PERÍODO:")
            if (requests.isEmpty()) {
                appendLine("• Nenhum dia selecionado.")
            } else {
                requests.sortedBy { it.targetDate }.forEach { req ->
                    val brDate = formatBrDate(req.targetDate)
                    val duration = DurationFormatter.formatUnsignedMinutes(req.requestedMinutes)
                    appendLine("• $brDate — Carga: $duration (${req.justification})")
                }
            }
            appendLine()
            appendLine("RESUMO DO SALDO (V154 / D036 / C502):")
            appendLine("• Saldo acumulado nos espelhos: ${balanceReport.formattedNetSheetBalance}")
            appendLine("• Total agendado: -${DurationFormatter.formatUnsignedMinutes(balanceReport.plannedCompensationMinutes)}")
            appendLine("• Saldo restante: ${balanceReport.formattedAvailableBalance}")
            appendLine()
            appendLine("Atenciosamente,")
            appendLine(employeeName)
        }

        return CoordinatorSharePayload(
            recipientEmail = coordinatorEmail.trim(),
            subject = subject,
            body = body.trimEnd()
        )
    }

    private fun formatBrDate(isoDate: String): String {
        return runCatching {
            LocalDate.parse(isoDate).format(BR_DATE_FORMATTER)
        }.getOrDefault(isoDate)
    }

    companion object {
        private val BR_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    }
}
