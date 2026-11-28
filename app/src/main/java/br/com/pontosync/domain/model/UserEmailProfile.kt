package br.com.pontosync.domain.model

/**
 * Perfil configurável localmente pelo usuário para estruturar e-mails de compensação
 * e justificativa de ponto para qualquer colaborador ou empresa.
 */
data class UserEmailProfile(
    val employeeName: String = "",
    val employeeRole: String = "",
    val coordinatorEmail: String = "",
    val recipientGreeting: String = DEFAULT_RECIPIENT_GREETING,
    val hrEmail: String = ""
) {
    companion object {
        const val DEFAULT_RECIPIENT_GREETING = "Coordenação"
    }
}
