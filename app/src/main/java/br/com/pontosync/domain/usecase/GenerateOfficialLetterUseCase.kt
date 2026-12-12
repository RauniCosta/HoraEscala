package br.com.pontosync.domain.usecase

import br.com.pontosync.domain.model.CreditCompensationMode
import br.com.pontosync.domain.model.DebitCompensationMode
import br.com.pontosync.domain.model.DurationFormatter
import br.com.pontosync.domain.model.GeneratedOfficialLetter
import br.com.pontosync.domain.model.OfficialLetterRequest
import br.com.pontosync.domain.model.OfficialLetterType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Gerador determinístico fiel aos 3 modelos oficiais de carta ao Gerente:
 * 1. Compensação de horas a crédito
 * 2. Compensação de horas a débito (com regra de proibição de uso do intervalo de refeição)
 * 3. Lançamento de faltas e/ou atrasos (> 15 min) a débito no banco de horas
 */
class GenerateOfficialLetterUseCase {

    private val brDateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    operator fun invoke(request: OfficialLetterRequest): GeneratedOfficialLetter {
        return when (request.type) {
            OfficialLetterType.CREDIT_COMPENSATION -> buildCreditLetter(request)
            OfficialLetterType.DEBIT_COMPENSATION -> buildDebitLetter(request)
            OfficialLetterType.DEBIT_ABSENCES_DELAYS -> buildAbsencesDelaysLetter(request)
        }
    }

    private fun buildCreditLetter(req: OfficialLetterRequest): GeneratedOfficialLetter {
        val errors = mutableListOf<String>()
        val totalLabel = formatHoursHuman(req.totalMinutes)
        if (req.totalMinutes <= 0) {
            errors.add("Informe as datas ou a carga horária a compensar.")
        }

        val detailClause = when (req.creditMode) {
            CreditCompensationMode.DATE_PERIOD -> {
                val startBr = formatIsoToBr(req.periodStartIso)
                val endBr = formatIsoToBr(req.periodEndIso)
                if (startBr.isBlank() || endBr.isBlank()) {
                    errors.add("Informe a data inicial e final do período.")
                }
                "de ${startBr.ifBlank { "dd/mm/aaaa" }} até ${endBr.ifBlank { "dd/mm/aaaa" }}, compensarei $totalLabel."
            }
            CreditCompensationMode.SPECIFIC_DAYS -> {
                val datesBr = req.selectedDates.sorted().mapNotNull { formatIsoToBr(it).takeIf { s -> s.isNotBlank() } }
                if (datesBr.isEmpty()) {
                    errors.add("Selecione pelo menos um dia no calendário.")
                }
                val prefix = if (datesBr.size > 1) "nos dias" else "no dia"
                "$prefix ${datesBr.joinToString(", ").ifBlank { "dd/mm/aaaa" }} compensarei $totalLabel."
            }
            CreditCompensationMode.PARTIAL_DAY -> {
                val startBr = formatIsoToBr(req.periodStartIso)
                val endBr = formatIsoToBr(req.periodEndIso)
                if (startBr.isBlank() || endBr.isBlank()) {
                    errors.add("Informe o período da compensação parcial.")
                }
                if (req.partialDailyMinutes <= 0) {
                    errors.add("Informe a quantidade diária de horas/minutos.")
                }
                val dailyLabel = formatHoursHuman(req.partialDailyMinutes)
                "${req.partialDirection.phrase} $dailyLabel durante o período de ${startBr.ifBlank { "dd/mm/aaaa" }} até ${endBr.ifBlank { "dd/mm/aaaa" }} para compensar $totalLabel."
            }
        }

        val body = buildString {
            appendLine(formatHeaderDate(req.city, req.issueDate))
            appendLine()
            appendLine("A(o)")
            appendLine("Sr.(a) Gerente ${req.unitDepartment.trim().ifBlank { "______________________" }}")
            appendLine()
            appendLine(
                "${formatEmployeeIdentifier(req.employeeName, req.employeeId)}, funcionário(a) desta unidade/Gerência/Diretoria, " +
                    "solicito autorização para ausentar-me do trabalho, com a finalidade de compensar $totalLabel que possuo a crédito, conforme abaixo:"
            )
            appendLine()
            appendLine(detailClause.replaceFirstChar { it.uppercase() })
            appendLine()
            appendLine("Atenciosamente,")
            appendLine()
            appendLine("________________________________________")
            appendLine("Assinatura do Funcionário")
            appendLine()
            appendLine("________________________________________")
            append("Autorização da Gerência")
        }

        return GeneratedOfficialLetter(
            type = req.type,
            fileName = "CARTA_COMPENSACAO_CREDITO_${req.issueDate}.pdf",
            emailSubject = "Carta de Compensação de Horas a Crédito — ${req.employeeName.trim().ifBlank { "Colaborador" }}",
            bodyText = body,
            totalHoursLabel = totalLabel,
            validationErrors = errors
        )
    }

    private fun buildDebitLetter(req: OfficialLetterRequest): GeneratedOfficialLetter {
        val errors = mutableListOf<String>()
        val totalLabel = formatHoursHuman(req.totalMinutes)
        if (req.totalMinutes <= 0) {
            errors.add("Informe o total de horas a débito que serão compensadas.")
        }
        if (!req.confirmedNoMealBreakCompensation) {
            errors.add("Confirme que a compensação não utilizará o intervalo de descanso e refeição.")
        }

        val detailClause = when (req.debitMode) {
            DebitCompensationMode.DATE_PERIOD -> {
                val startBr = formatIsoToBr(req.periodStartIso)
                val endBr = formatIsoToBr(req.periodEndIso)
                if (startBr.isBlank() || endBr.isBlank()) {
                    errors.add("Informe a data inicial e final do período de compensação.")
                }
                val dailyLabel = formatHoursHuman(req.debitDailyMinutes)
                "de ${startBr.ifBlank { "dd/mm/aaaa" }} até ${endBr.ifBlank { "dd/mm/aaaa" }}, ${req.debitDirection.phrase} $dailyLabel, totalizando a compensação de $totalLabel."
            }
            DebitCompensationMode.SPECIFIC_DAYS -> {
                val datesBr = req.selectedDates.sorted().mapNotNull { formatIsoToBr(it).takeIf { s -> s.isNotBlank() } }
                if (datesBr.isEmpty()) {
                    errors.add("Selecione pelo menos um dia para compensação a débito.")
                }
                val prefix = if (datesBr.size > 1) "nos dias" else "no dia"
                "$prefix ${datesBr.joinToString(", ").ifBlank { "dd/mm/aaaa" }} compensarei $totalLabel."
            }
        }

        val body = buildString {
            appendLine(formatHeaderDate(req.city, req.issueDate))
            appendLine()
            appendLine("A(o)")
            appendLine("Sr.(a) Gerente ${req.unitDepartment.trim().ifBlank { "______________________" }}")
            appendLine()
            appendLine(
                "${formatEmployeeIdentifier(req.employeeName, req.employeeId)}, funcionário(a) desta unidade/Gerência/Diretoria, " +
                    "solicito autorização para compensar $totalLabel que possuo a débito, conforme abaixo:"
            )
            appendLine()
            appendLine(detailClause.replaceFirstChar { it.uppercase() })
            appendLine()
            appendLine("Obs.: Declaro ciência de que o intervalo para descanso e refeição não será utilizado para compensação de horas a débito.")
            appendLine()
            appendLine("Atenciosamente,")
            appendLine()
            appendLine("________________________________________")
            appendLine("Assinatura do Funcionário")
            appendLine()
            appendLine("________________________________________")
            append("Autorização da Gerência")
        }

        return GeneratedOfficialLetter(
            type = req.type,
            fileName = "CARTA_COMPENSACAO_DEBITO_${req.issueDate}.pdf",
            emailSubject = "Carta de Compensação de Horas a Débito — ${req.employeeName.trim().ifBlank { "Colaborador" }}",
            bodyText = body,
            totalHoursLabel = totalLabel,
            validationErrors = errors
        )
    }

    private fun buildAbsencesDelaysLetter(req: OfficialLetterRequest): GeneratedOfficialLetter {
        val errors = mutableListOf<String>()
        val activeIncidents = req.incidents.filter { it.selected && it.durationMinutes > 0 }
        if (activeIncidents.isEmpty()) {
            errors.add("Selecione ou adicione ao menos uma falta ou atraso superior a 15 minutos.")
        }

        val totalDebitMinutes = activeIncidents.sumOf { it.durationMinutes }
        val totalLabel = formatHoursHuman(totalDebitMinutes)
        val requiresCompensationPlan = totalDebitMinutes > req.availableCreditMinutes.coerceAtLeast(0)

        if (requiresCompensationPlan && req.fallbackCompensationPeriod.isBlank()) {
            errors.add("Saldo a crédito insuficiente para cobrir o débito ($totalLabel). Informe o período de compensação na própria carta.")
        }

        val body = buildString {
            appendLine(formatHeaderDate(req.city, req.issueDate))
            appendLine()
            appendLine("A(o)")
            appendLine("Sr.(a) Gerente ${req.unitDepartment.trim().ifBlank { "______________________" }}")
            appendLine()
            appendLine(
                "${formatEmployeeIdentifier(req.employeeName, req.employeeId)}, funcionário(a) desta unidade/Gerência/Diretoria, " +
                    "solicito que a(s) falta(s) e/ou atraso(s) sejam lançados a débito no banco de horas, conforme abaixo:"
            )
            appendLine()
            if (activeIncidents.isEmpty()) {
                appendLine("dd/mm/aaaa  ___ minutos/horas - falta/atraso")
            } else {
                activeIncidents.forEach { item ->
                    val dateBr = formatIsoToBr(item.isoDate).ifBlank { item.isoDate }
                    appendLine("$dateBr  ${item.formattedDuration} - ${item.kindLabel}")
                }
            }
            if (requiresCompensationPlan) {
                appendLine()
                appendLine(
                    "Por não possuir horas a crédito suficientes no banco de horas para cobrir o total de $totalLabel, " +
                        "informo que realizarei a compensação no período: ${req.fallbackCompensationPeriod.trim().ifBlank { "____________________" }}."
                )
            }
            appendLine()
            appendLine("Atenciosamente,")
            appendLine()
            appendLine("________________________________________")
            appendLine("Assinatura do Funcionário")
            appendLine()
            appendLine("________________________________________")
            append("Autorização da Gerência")
        }

        return GeneratedOfficialLetter(
            type = req.type,
            fileName = "CARTA_LANCAMENTO_DEBITO_FALTAS_${req.issueDate}.pdf",
            emailSubject = "Solicitação de Lançamento de Faltas/Atrasos a Débito — ${req.employeeName.trim().ifBlank { "Colaborador" }}",
            bodyText = body,
            totalHoursLabel = totalLabel,
            requiresCompensationPeriodInModel3 = requiresCompensationPlan,
            validationErrors = errors
        )
    }

    private fun formatHeaderDate(city: String, date: LocalDate): String {
        val monthName = MONTHS_PT.getOrElse(date.monthValue - 1) { "mês" }
        val cityLabel = city.trim().ifBlank { "______________" }
        return "$cityLabel, ${date.dayOfMonth} de $monthName de ${date.year}"
    }

    private fun formatEmployeeIdentifier(name: String, id: String): String {
        val cleanName = name.trim()
        val cleanId = id.trim()
        return when {
            cleanName.isNotBlank() && cleanId.isNotBlank() -> "$cleanName (ID $cleanId)"
            cleanName.isNotBlank() -> cleanName
            cleanId.isNotBlank() -> "ID $cleanId"
            else -> "(NOME e ID)"
        }
    }

    private fun formatIsoToBr(iso: String): String {
        val trimmed = iso.trim()
        if (trimmed.isBlank()) return ""
        return runCatching { LocalDate.parse(trimmed).format(brDateFmt) }.getOrDefault(trimmed)
    }

    private fun formatHoursHuman(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        return "${DurationFormatter.formatUnsignedMinutes(safe)} hora(s)"
    }

    companion object {
        private val MONTHS_PT = listOf(
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
        )
    }
}
