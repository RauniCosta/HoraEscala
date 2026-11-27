package br.com.pontosync.domain.model

/**
 * Identificadores oficiais de verbas do espelho de ponto.
 * Contrato de domínio imutável conforme AGENTS.md: V003, V154, V171, D036, C502.
 */
enum class VerbaCode(val code: String, val defaultDescription: String) {
    V003("V003", "Salario"),
    V154("V154", "Hora Extra 100%"),
    V171("V171", "Adicional Noturno"),
    D036("D036", "Atrasos"),
    C502("C502", "Compensacao"),
    C300("C300", "Faltas Abonadas - Ponto"),
    C503("C503", "Servico Externo"),
    UNKNOWN("UNKNOWN", "Outras Verbas");

    companion object {
        fun fromRawCode(raw: String): VerbaCode {
            val normalized = raw.trim().uppercase()
            return entries.firstOrNull { it.code == normalized } ?: UNKNOWN
        }
    }
}

enum class DayType {
    TRA,
    COM,
    DSR;

    companion object {
        fun fromRaw(raw: String): DayType {
            return when (raw.trim().uppercase()) {
                "TRA" -> TRA
                "COM" -> COM
                "DSR" -> DSR
                else -> TRA
            }
        }
    }
}

data class EmployeeInfo(
    val employerName: String,
    val cnpj: String,
    val employeeName: String,
    val role: String,
    val weeklyContractHours: Int,
    val admissionDate: String,
    val cpf: String,
    val department: String,
    val location: String
)

data class WorkScheduleEntry(
    val scaleCode: String,
    val scaleName: String,
    val turn: Int,
    val startDate: String,
    val endDate: String?,
    val scheduleId: String,
    val entryTime: String,
    val intervalStart: String?,
    val intervalReturn: String?,
    val exitTime: String,
    val mandatoryInterval: Boolean
)

data class DailyPunch(
    val date: String,
    val dayOfWeek: String,
    val dayType: DayType,
    val entrada: String?,
    val intervalo: String?,
    val retorno: String?,
    val saida: String?,
    val extraPunches: List<String> = emptyList(),
    val observation: String = ""
) {
    val allPunches: List<String>
        get() = listOfNotNull(entrada, intervalo, retorno, saida) + extraPunches
}

data class PayrollVerba(
    val rawCode: String,
    val verbaCode: VerbaCode,
    val description: String,
    val hours: Int,
    val minutes: Int
) {
    val totalMinutes: Int
        get() = (hours * 60) + minutes

    val formattedDuration: String
        get() = "%02d:%02d".format(hours, minutes)
}

data class TimeCardSheet(
    val referenceYearMonth: String,
    val employee: EmployeeInfo,
    val schedules: List<WorkScheduleEntry>,
    val dailyPunches: List<DailyPunch>,
    val verbas: List<PayrollVerba>,
    val digitalAcceptanceTimestamp: String? = null
) {
    fun minutesForVerba(code: VerbaCode): Int =
        verbas.filter { it.verbaCode == code }.sumOf { it.totalMinutes }
}
