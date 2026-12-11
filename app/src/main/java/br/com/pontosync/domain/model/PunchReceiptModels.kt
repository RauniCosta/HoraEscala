package br.com.pontosync.domain.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Origem da captura do comprovante de registro de ponto (Portaria 671 / REP-P).
 */
enum class PunchReceiptSource(val label: String) {
    WEBVIEW_AUTO("PontoWeb (automático)"),
    WEBVIEW_DOWNLOAD("PontoWeb (PDF)"),
    PDF_IMPORT("PDF importado"),
    SHARE_INTENT("Compartilhado"),
    MANUAL("Manual")
}

/**
 * Comprovante oficial de registro de ponto do trabalhador (Portaria 671 / PontoWeb).
 * O NSR (Número Sequencial de Registro) identifica unicamente cada batida.
 */
data class PunchReceipt(
    val nsr: String,
    val isoDate: String, // YYYY-MM-DD
    val time: String, // HH:MM
    val employerName: String = "",
    val employerCnpj: String = "",
    val location: String = "",
    val employeeName: String = "",
    val employeeCpf: String = "",
    val inpi: String = "",
    val authHash: String = "",
    val source: PunchReceiptSource = PunchReceiptSource.PDF_IMPORT,
    val capturedAtEpochMillis: Long = 0L
) {
    val referenceYearMonth: String
        get() = if (isoDate.length >= 7) isoDate.substring(0, 7) else ""

    val shortHash: String
        get() = if (authHash.length > 16) {
            "${authHash.take(8)}…${authHash.takeLast(6)}"
        } else {
            authHash
        }
}

/**
 * Configuração dos lembretes de marcação de ponto nos intervalos de escala.
 */
data class PunchReminderConfig(
    val enabled: Boolean = false,
    val scaleCode: String = DEFAULT_SCALE_CODE,
    val leadMinutes: Int = DEFAULT_LEAD_MINUTES,
    val skipHolidays: Boolean = true,
    val skipCompensations: Boolean = true,
    val portalUrl: String = DEFAULT_PORTAL_URL
) {
    companion object {
        const val DEFAULT_SCALE_CODE = "P1383"
        const val DEFAULT_LEAD_MINUTES = 5
        const val DEFAULT_PORTAL_URL = "https://pontoweb.sp.senac.br/app/login"
        val LEAD_MINUTE_OPTIONS = listOf(0, 5, 10, 15)
    }
}

/**
 * Rótulo semântico de uma batida prevista na escala do dia.
 */
enum class PunchSlotLabel(val title: String) {
    ENTRADA("Entrada"),
    SAIDA_INTERVALO("Saída intervalo"),
    RETORNO_INTERVALO("Retorno intervalo"),
    SAIDA("Saída"),
    EXTRA("Marcação extra")
}

/**
 * Horário previsto na escala cruzado com o comprovante já coletado (se houver).
 */
data class ScheduledPunchSlot(
    val slotIndex: Int, // 1..4
    val label: PunchSlotLabel,
    val expectedTime: String, // HH:MM
    val matchedReceipt: PunchReceipt? = null
) {
    val isCollected: Boolean
        get() = matchedReceipt != null
}

/**
 * Próximo lembrete calculado para agendamento no AlarmManager.
 */
data class NextPunchReminder(
    val triggerDateTime: LocalDateTime,
    val expectedPunchDate: LocalDate,
    val expectedPunchTime: LocalTime,
    val slotIndex: Int,
    val slotLabel: PunchSlotLabel,
    val leadMinutes: Int
) {
    val expectedTimeFormatted: String
        get() = "%02d:%02d".format(expectedPunchTime.hour, expectedPunchTime.minute)

    val triggerTimeFormatted: String
        get() = "%02d:%02d".format(triggerDateTime.hour, triggerDateTime.minute)

    val expectedIsoDate: String
        get() = expectedPunchDate.toString()
}

/**
 * Resumo do dia atual (ou de um dia específico) cruzando escala prevista × comprovantes coletados.
 */
data class DailyPunchTrackingSummary(
    val isoDate: String,
    val dayNamePt: String,
    val isWorkDay: Boolean,
    val offReason: String?,
    val expectedWorkloadMinutes: Int,
    val slots: List<ScheduledPunchSlot>,
    val receipts: List<PunchReceipt>,
    val extraReceipts: List<PunchReceipt>,
    val workedMinutes: Int?,
    val deltaMinutes: Int?,
    val isOddPunchCount: Boolean
) {
    val collectedExpectedCount: Int
        get() = slots.count { it.isCollected }

    val totalExpectedCount: Int
        get() = slots.size

    val isAllExpectedCollected: Boolean
        get() = isWorkDay && totalExpectedCount > 0 && collectedExpectedCount == totalExpectedCount
}
