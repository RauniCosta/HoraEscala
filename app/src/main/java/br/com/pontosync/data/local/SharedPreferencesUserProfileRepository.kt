package br.com.pontosync.data.local

import android.content.Context
import br.com.pontosync.domain.model.UserEmailProfile
import br.com.pontosync.domain.repository.UserProfileRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Persistência local leve (SharedPreferences) para o perfil de e-mail de qualquer usuário do app.
 */
class SharedPreferencesUserProfileRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : UserProfileRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val profileFlow = MutableStateFlow(readProfile())

    override fun observeProfile(): Flow<UserEmailProfile> = profileFlow.asStateFlow()

    override suspend fun saveProfile(profile: UserEmailProfile) = withContext(ioDispatcher) {
        val sanitized = profile.copy(
            employeeName = profile.employeeName.trim(),
            employeeRole = profile.employeeRole.trim(),
            coordinatorEmail = profile.coordinatorEmail.trim(),
            recipientGreeting = profile.recipientGreeting.trim()
                .ifBlank { UserEmailProfile.DEFAULT_RECIPIENT_GREETING },
            hrEmail = profile.hrEmail.trim()
        )
        prefs.edit()
            .putString(KEY_NAME, sanitized.employeeName)
            .putString(KEY_ROLE, sanitized.employeeRole)
            .putString(KEY_COORD_EMAIL, sanitized.coordinatorEmail)
            .putString(KEY_GREETING, sanitized.recipientGreeting)
            .putString(KEY_HR_EMAIL, sanitized.hrEmail)
            .apply()
        profileFlow.value = sanitized
    }

    private fun readProfile(): UserEmailProfile = UserEmailProfile(
        employeeName = prefs.getString(KEY_NAME, "").orEmpty(),
        employeeRole = prefs.getString(KEY_ROLE, "").orEmpty(),
        coordinatorEmail = prefs.getString(KEY_COORD_EMAIL, "").orEmpty(),
        recipientGreeting = prefs.getString(KEY_GREETING, UserEmailProfile.DEFAULT_RECIPIENT_GREETING)
            .orEmpty()
            .ifBlank { UserEmailProfile.DEFAULT_RECIPIENT_GREETING },
        hrEmail = prefs.getString(KEY_HR_EMAIL, "").orEmpty()
    )

    companion object {
        private const val PREFS_NAME = "pontosync_user_profile"
        private const val KEY_NAME = "employee_name"
        private const val KEY_ROLE = "employee_role"
        private const val KEY_COORD_EMAIL = "coordinator_email"
        private const val KEY_GREETING = "recipient_greeting"
        private const val KEY_HR_EMAIL = "hr_email"
    }
}

class InMemoryUserProfileRepository(
    initial: UserEmailProfile = UserEmailProfile()
) : UserProfileRepository {
    private val flow = MutableStateFlow(initial)
    override fun observeProfile(): Flow<UserEmailProfile> = flow.asStateFlow()
    override suspend fun saveProfile(profile: UserEmailProfile) {
        flow.value = profile
    }
}
