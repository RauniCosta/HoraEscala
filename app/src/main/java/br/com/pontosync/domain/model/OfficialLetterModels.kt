package br.com.pontosync.domain.model

import java.time.LocalDate

/**
 * Os 3 modelos oficiais de carta ao Gerente para gestão do Banco de Horas.
 */
enum class OfficialLetterType(
    val shortTitle: String,
    val fullTitle: String
) {
    CREDIT_COMPENSATION(
        shortTitle = "1 · Crédito",
        fullTitle = "Carta de Compensação de Horas a Crédito"
    ),
    DEBIT_COMPENSATION(
        shortTitle = "2 · Débito",
        fullTitle = "Carta de Compensação de Horas a Débito"
    ),
    DEBIT_ABSENCES_DELAYS(
        shortTitle = "3 · Faltas/Atrasos",
        fullTitle = "Carta de Lançamento de Faltas/Atrasos a Débito"
    )
}

enum class CreditCompensationMode(val label: String) {
    SPECIFIC_DAYS("Dia(s)"),
    DATE_PERIOD("Período"),
    PARTIAL_DAY("Parte do dia")
}

enum class DebitCompensationMode(val label: String) {
    DATE_PERIOD("Período"),
    SPECIFIC_DAYS("Dia(s)")
}

enum class PartialDayDirection(val phrase: String, val chipLabel: String) {
    ARRIVE_LATER("chegarei mais tarde", "Chegar mais tarde"),
    LEAVE_EARLIER("sairei mais cedo", "Sair mais cedo")
}

enum class DebitShiftDirection(val phrase: String, val chipLabel: String) {
    ARRIVE_EARLIER("chegarei mais cedo", "Chegar mais cedo"),
    LEAVE_LATER("sairei mais tarde", "Sair mais tarde")
}

/**
 * Ocorrência individual de falta ou atraso superior a 15 minutos para o Modelo 3.
 */
data class DebitIncidentItem(
    val isoDate: String, // YYYY-MM-DD
    val durationMinutes: Int,
    val kindLabel: String, // "falta" ou "atraso"
    val selected: Boolean = true
) {
    val formattedDuration: String
        get() = if (durationMinutes >= 60) {
            "${DurationFormatter.formatUnsignedMinutes(durationMinutes)} horas"
        } else {
            "$durationMinutes minutos"
        }
}

/**
 * Dados completos para geração de qualquer uma das 3 cartas oficiais.
 */
data class OfficialLetterRequest(
    val type: OfficialLetterType,
    val issueDate: LocalDate = LocalDate.now(),
    val city: String = "",
    val unitDepartment: String = "",
    val employeeName: String = "",
    val employeeId: String = "",
    // Modelo 1 (Crédito)
    val creditMode: CreditCompensationMode = CreditCompensationMode.SPECIFIC_DAYS,
    val selectedDates: List<String> = emptyList(), // ISO YYYY-MM-DD
    val periodStartIso: String = "",
    val periodEndIso: String = "",
    val totalMinutes: Int = 0,
    val partialDailyMinutes: Int = 60,
    val partialDirection: PartialDayDirection = PartialDayDirection.LEAVE_EARLIER,
    // Modelo 2 (Débito)
    val debitMode: DebitCompensationMode = DebitCompensationMode.DATE_PERIOD,
    val debitDailyMinutes: Int = 60,
    val debitDirection: DebitShiftDirection = DebitShiftDirection.LEAVE_LATER,
    val confirmedNoMealBreakCompensation: Boolean = false,
    // Modelo 3 (Faltas/Atrasos > 15 min)
    val incidents: List<DebitIncidentItem> = emptyList(),
    val availableCreditMinutes: Int = 0,
    val fallbackCompensationPeriod: String = ""
)

/**
 * Resultado determinístico da geração da carta oficial (texto + metadados para PDF e e-mail).
 */
data class GeneratedOfficialLetter(
    val type: OfficialLetterType,
    val fileName: String,
    val emailSubject: String,
    val bodyText: String,
    val totalHoursLabel: String,
    val requiresCompensationPeriodInModel3: Boolean = false,
    val validationErrors: List<String> = emptyList()
) {
    val isValid: Boolean
        get() = validationErrors.isEmpty()
}
