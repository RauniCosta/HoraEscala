package br.com.pontosync.domain.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Quinzena ativa dentro do mês/período definido pelo RH.
 */
enum class JustificationFortnight(
    val label: String,
    val shortLabel: String
) {
    FIRST("1ª quinzena", "1ª"),
    SECOND("2ª quinzena", "2ª")
}

/**
 * Impacto no saldo diário gerado após preencher marcações faltantes de uma linha "Ímpar".
 */
enum class ImparBalanceImpact(val label: String) {
    NONE("Dentro da escala"),
    CREDITO("Crédito"),
    DEBITO("Débito")
}

/**
 * Avaliação determinística do saldo resultante ao completar as marcações de uma linha "Ímpar".
 */
data class ImparBalanceEvaluation(
    val totalPunchCount: Int,
    val isPunchCountEven: Boolean,
    val workedMinutes: Int?,
    val expectedMinutes: Int?,
    val deltaMinutes: Int?,
    val impact: ImparBalanceImpact
) {
    val requiresBalanceReason: Boolean
        get() = impact == ImparBalanceImpact.CREDITO || impact == ImparBalanceImpact.DEBITO
}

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
    val missingPunches: Map<Int, String> = emptyMap(), // slot 1..8 (1ªMar..8ªMar) -> HH:MM
    val balanceReason: String = "" // motivo adicional quando marcação faltante gera Crédito ou Débito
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

    val periodStartDate: LocalDate?
        get() = parseBrDate(periodStart) ?: rows.firstOrNull()?.let { parseIsoDate(it.isoDate) }

    val periodEndDate: LocalDate?
        get() = parseBrDate(periodEnd) ?: rows.lastOrNull()?.let { parseIsoDate(it.isoDate) }

    /**
     * Chave determinística do período definido pelo RH (ex.: "2026-11-01_2026-11-30"),
     * usada para persistir o corte da 1ª quinzena e destravar a 2ª quinzena.
     */
    val periodKey: String
        get() {
            val start = periodStartDate
            val end = periodEndDate
            return if (start != null && end != null) {
                "${start}_${end}"
            } else {
                "${periodStart.trim()}_${periodEnd.trim()}".ifBlank { "default_period" }
            }
        }

    /**
     * Sugere o dia 15 (ou ponto médio do período) como corte padrão da 1ª quinzena.
     */
    fun defaultFirstFortnightCutoff(): LocalDate? {
        val start = periodStartDate ?: return null
        val end = periodEndDate ?: return start
        val midMonthCandidate = runCatching { start.withDayOfMonth(15) }.getOrNull()
        return if (midMonthCandidate != null && !midMonthCandidate.isBefore(start) && !midMonthCandidate.isAfter(end)) {
            midMonthCandidate
        } else {
            val totalDays = java.time.temporal.ChronoUnit.DAYS.between(start, end).coerceAtLeast(0L)
            start.plusDays(totalDays / 2)
        }
    }

    fun suggestedFileName(): String {
        val monthPart = periodStart.split("/").let { parts ->
            if (parts.size == 3) "${parts[1]}_${parts[2]}" else "PREENCHIDA"
        }
        return "JUSTIFICATIVA_PONTO_${monthPart}_PREENCHIDA.pdf"
    }

    private fun parseBrDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value.trim(), BR_DATE_FORMATTER) }.getOrNull()

    private fun parseIsoDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value.trim()) }.getOrNull()

    companion object {
        private val BR_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    }
}

/**
 * Sumário determinístico de validação das justificativas exigidas para a quinzena e data de preenchimento.
 */
data class JustificationValidationSummary(
    val requiredCount: Int,
    val completedCount: Int,
    val pendingCount: Int,
    val ignoredFutureAbsencesCount: Int,
    val isReadyToExport: Boolean,
    val skippedFirstFortnightCount: Int = 0
)
