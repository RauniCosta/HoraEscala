package br.com.pontosync.domain.model

/**
 * Perfil configurável localmente pelo usuário para estruturar cartas oficiais (Modelos 1, 2 e 3)
 * e e-mails de compensação e justificativa de ponto.
 */
data class UserEmailProfile(
    val employeeName: String = "",
    val employeeRole: String = "",
    val coordinatorEmail: String = "",
    val recipientGreeting: String = DEFAULT_RECIPIENT_GREETING,
    val hrEmail: String = "",
    val employeeId: String = "",
    val city: String = "",
    val unitDepartment: String = ""
) {
    val nameWithId: String
        get() = when {
            employeeName.isNotBlank() && employeeId.isNotBlank() -> "${employeeName.trim()} (ID ${employeeId.trim()})"
            employeeName.isNotBlank() -> employeeName.trim()
            employeeId.isNotBlank() -> "ID ${employeeId.trim()}"
            else -> "[Nome e ID]"
        }

    companion object {
        const val DEFAULT_RECIPIENT_GREETING = "Coordenação"
    }
}
