package br.com.pontosync.domain.model

/**
 * Tipos oficiais encontrados na coluna "Justificar" do relatório RVE0202R (RH).
 */
enum class JustificationType(val label: String) {
    CREDITO("Crédito"),
    DEBITO("Débito"),
    IMPAR("Ímpar"),
    FALTA("Falta"),
    NONE("");

    companion object {
        fun fromRaw(raw: String): JustificationType {
            val normalized = raw.trim().lowercase()
                .replace("é", "e")
                .replace("í", "i")
                .replace("á", "a")
            return when {
                normalized.startsWith("credito") -> CREDITO
                normalized.startsWith("debito") -> DEBITO
                normalized.startsWith("impar") -> IMPAR
                normalized.startsWith("falta") -> FALTA
                else -> NONE
            }
        }
    }
}

/**
 * Linha diária extraída do relatório RVE0202R com sua posição exata na página do PDF.
 */
data class JustificationRow(
    val isoDate: String, // YYYY-MM-DD
    val displayDate: String, // DD/MM/YY
    val dayOfWeek: String, // SEG, TER, QUA, QUI, SEX, SAB, DOM
    val registeredPunches: List<String>,
    val dayBalance: String, // ex: 0:39, -4:00, -7:32
    val type: JustificationType,
    val existingNote: String = "",
    val pageIndex: Int = 0, // 0-based
    val rowIndexOnPage: Int = 0, // 0..14
    val reason: String = "",
    val missingPunches: Map<Int, String> = emptyMap() // slot 1..8 (1ªMar..8ªMar) -> HH:MM
)

/**
 * Documento estruturado do Relatório de Justificativa de Ponto (RVE0202R).
 */
data class JustificationDocument(
    val unit: String,
    val department: String,
    val employeeId: String,
    val employeeName: String,
    val role: String,
    val periodStart: String, // DD/MM/YYYY
    val periodEnd: String, // DD/MM/YYYY
    val totalBalance: String,
    val rows: List<JustificationRow>,
    val weekdaySchedule: Map<String, List<String>> = emptyMap() // "SEG" -> ["13:30","17:30","18:30","22:26"]
) {
    val periodLabel: String
        get() = if (periodStart.isNotBlank() && periodEnd.isNotBlank()) {
            "$periodStart a $periodEnd"
        } else {
            ""
        }

    fun suggestedFileName(): String {
        val monthPart = periodStart.split("/").let { parts ->
            if (parts.size == 3) "${parts[1]}_${parts[2]}" else "PREENCHIDA"
        }
        return "JUSTIFICATIVA_PONTO_${monthPart}_PREENCHIDA.pdf"
    }
}

/**
 * Sumário determinístico de validação das justificativas exigidas para a data de preenchimento.
 */
data class JustificationValidationSummary(
    val requiredCount: Int,
    val completedCount: Int,
    val pendingCount: Int,
    val ignoredFutureAbsencesCount: Int,
    val isReadyToExport: Boolean
)
