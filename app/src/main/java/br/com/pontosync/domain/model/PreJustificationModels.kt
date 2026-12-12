package br.com.pontosync.domain.model

/**
 * Rascunho de pré-justificativa salvo pelo colaborador a partir das marcações do mês,
 * usado para pré-preencher automaticamente o relatório RVE0202R quando o RH enviar o PDF.
 */
data class PreJustificationDraft(
    val isoDate: String, // YYYY-MM-DD
    val expectedType: JustificationType = JustificationType.NONE,
    val reason: String = "",
    val missingPunches: Map<Int, String> = emptyMap(),
    val balanceReason: String = "",
    val updatedAtEpochMillis: Long = 0L
) {
    val hasAnyContent: Boolean
        get() = reason.isNotBlank() ||
            balanceReason.isNotBlank() ||
            missingPunches.values.any { it.isNotBlank() }
}

/**
 * Desvio diário detectado a partir dos comprovantes coletados (vs. escala ativa),
 * combinado com eventual pré-justificativa já preparada pelo usuário.
 */
data class DetectedMonthDeviation(
    val isoDate: String,
    val dayOfWeek: String,
    val registeredPunches: List<String>,
    val detectedType: JustificationType,
    val deltaMinutes: Int, // positivo = crédito, negativo = débito/falta
    val draft: PreJustificationDraft? = null
) {
    val formattedDelta: String
        get() = DurationFormatter.formatSignedMinutes(deltaMinutes)

    val isPrepared: Boolean
        get() {
            val d = draft ?: return false
            if (d.reason.isBlank()) return false
            if (detectedType == JustificationType.IMPAR) {
                val hasValidMissing = d.missingPunches.values.any { it.trim().matches(Regex("""^([01]\d|2[0-3]):[0-5]\d$""")) }
                if (!hasValidMissing) return false
            }
            return true
        }
}

/**
 * Previsão mensal do Banco de Horas calculada pelos comprovantes coletados
 * e comparada com a homologação oficial do Espelho de Ponto quando disponível.
 */
data class MonthForecastSummary(
    val referenceYearMonth: String, // YYYY-MM
    val scaleCode: String,
    val receiptsCount: Int,
    val daysTracked: Int,
    val estimatedCreditMinutes: Int,
    val estimatedDebitMinutes: Int,
    val estimatedNetMinutes: Int,
    val isHomologated: Boolean,
    val homologatedNetMinutes: Int? = null
) {
    val varianceMinutes: Int?
        get() = homologatedNetMinutes?.let { it - estimatedNetMinutes }

    val formattedEstimatedNet: String
        get() = DurationFormatter.formatSignedMinutes(estimatedNetMinutes)
}

/**
 * Tipo de documento PDF identificado automaticamente pela Central de Importação.
 */
enum class DetectedPdfDocumentType(val label: String) {
    ESPELHO_PONTO("Espelho de Ponto (RH)"),
    JUSTIFICATION_REPORT("Relatório de Justificativa (RVE0202R)"),
    PUNCH_RECEIPTS("Comprovantes PontoWeb"),
    UNKNOWN("Desconhecido")
}
