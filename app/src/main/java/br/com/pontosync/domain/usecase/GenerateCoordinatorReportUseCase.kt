package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.OverallBalanceReport
import br.com.pontosync.domain.model.UserEmailProfile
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
        coordinatorEmail: String = "",
        recipientGreeting: String = UserEmailProfile.DEFAULT_RECIPIENT_GREETING,
        additionalNote: String = ""
    ): CoordinatorSharePayload {
        val cleanName = employeeName.trim()
        val cleanRole = role.trim()
        val cleanGreeting = recipientGreeting.trim()
            .ifBlank { UserEmailProfile.DEFAULT_RECIPIENT_GREETING }
        val cleanNote = additionalNote.trim()

        val subject = if (cleanName.isNotBlank()) {
            "Compensação de Horas - $cleanName"
        } else {
            "Solicitação de Compensação de Horas"
        }
        val totalRequestedMinutes = requests.sumOf { it.requestedMinutes }

        val body = buildString {
            appendLine("Olá, $cleanGreeting,")
            appendLine()
            appendLine("Informo os dias selecionados para compensação de banco de horas conforme a escala:")
            appendLine()
            if (cleanName.isNotBlank()) {
                val roleSuffix = if (cleanRole.isNotBlank()) " ($cleanRole)" else ""
                appendLine("• Colaborador: $cleanName$roleSuffix")
            } else if (cleanRole.isNotBlank()) {
                appendLine("• Cargo/Setor: $cleanRole")
            }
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
            if (cleanNote.isNotBlank()) {
                appendLine()
                appendLine("Observação: $cleanNote")
            }
            appendLine()
            appendLine("Atenciosamente,")
            appendLine(cleanName.ifBlank { "[Seu nome]" })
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

class GenerateJustificationEmailUseCase {

    operator fun invoke(
        employeeName: String,
        employeeRole: String,
        periodLabel: String,
        justifiedCount: Int,
        recipientEmail: String = "",
        recipientGreeting: String = "RH / Coordenação"
    ): CoordinatorSharePayload {
        val cleanName = employeeName.trim()
        val cleanRole = employeeRole.trim()
        val cleanPeriod = periodLabel.trim()
        val cleanGreeting = recipientGreeting.trim().ifBlank { "RH / Coordenação" }

        val subject = buildString {
            append("Justificativa de Ponto")
            if (cleanPeriod.isNotBlank()) append(" ($cleanPeriod)")
            if (cleanName.isNotBlank()) append(" - $cleanName")
        }

        val body = buildString {
            appendLine("Olá, $cleanGreeting,")
            appendLine()
            val periodClause = if (cleanPeriod.isNotBlank()) " referente ao período $cleanPeriod" else ""
            appendLine("Segue em anexo o relatório de justificativa de ponto preenchido$periodClause.")
            appendLine()
            if (cleanName.isNotBlank()) {
                val roleSuffix = if (cleanRole.isNotBlank()) " ($cleanRole)" else ""
                appendLine("• Colaborador: $cleanName$roleSuffix")
            }
            appendLine("• Ocorrências justificadas: $justifiedCount")
            appendLine()
            appendLine("Atenciosamente,")
            appendLine(cleanName.ifBlank { "[Seu nome]" })
        }

        return CoordinatorSharePayload(
            recipientEmail = recipientEmail.trim(),
            subject = subject,
            body = body.trimEnd()
        )
    }
}
