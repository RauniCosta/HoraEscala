package br.com.pontosync.data.local

import android.content.Context
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Persistência local em SharedPreferences (Dispatchers.IO) para as configurações
 * de lembrete de marcação de ponto nos intervalos de escala.
 */
class SharedPreferencesPunchReminderConfigRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PunchReminderConfigRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val flow = MutableStateFlow(readConfig())

    override fun observeConfig(): Flow<PunchReminderConfig> = flow.asStateFlow()

    override suspend fun getConfig(): PunchReminderConfig = withContext(ioDispatcher) {
        readConfig()
    }

    override suspend fun saveConfig(config: PunchReminderConfig) = withContext(ioDispatcher) {
        val sanitized = config.copy(
            scaleCode = config.scaleCode.trim().ifBlank { PunchReminderConfig.DEFAULT_SCALE_CODE },
            leadMinutes = config.leadMinutes.coerceIn(0, 60),
            portalUrl = config.portalUrl.trim().ifBlank { PunchReminderConfig.DEFAULT_PORTAL_URL }
        )
        prefs.edit()
            .putBoolean(KEY_ENABLED, sanitized.enabled)
            .putString(KEY_SCALE_CODE, sanitized.scaleCode)
            .putInt(KEY_LEAD_MINUTES, sanitized.leadMinutes)
            .putBoolean(KEY_SKIP_HOLIDAYS, sanitized.skipHolidays)
            .putBoolean(KEY_SKIP_COMPENSATIONS, sanitized.skipCompensations)
            .putString(KEY_PORTAL_URL, sanitized.portalUrl)
            .apply()
        flow.value = sanitized
    }

    private fun readConfig(): PunchReminderConfig = PunchReminderConfig(
        enabled = prefs.getBoolean(KEY_ENABLED, false),
        scaleCode = prefs.getString(KEY_SCALE_CODE, PunchReminderConfig.DEFAULT_SCALE_CODE)
            .orEmpty()
            .ifBlank { PunchReminderConfig.DEFAULT_SCALE_CODE },
        leadMinutes = prefs.getInt(KEY_LEAD_MINUTES, PunchReminderConfig.DEFAULT_LEAD_MINUTES),
        skipHolidays = prefs.getBoolean(KEY_SKIP_HOLIDAYS, true),
        skipCompensations = prefs.getBoolean(KEY_SKIP_COMPENSATIONS, true),
        portalUrl = prefs.getString(KEY_PORTAL_URL, PunchReminderConfig.DEFAULT_PORTAL_URL)
            .orEmpty()
            .ifBlank { PunchReminderConfig.DEFAULT_PORTAL_URL }
    )

    companion object {
        private const val PREFS_NAME = "pontosync_punch_reminders"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_SCALE_CODE = "scale_code"
        private const val KEY_LEAD_MINUTES = "lead_minutes"
        private const val KEY_SKIP_HOLIDAYS = "skip_holidays"
        private const val KEY_SKIP_COMPENSATIONS = "skip_compensations"
        private const val KEY_PORTAL_URL = "portal_url"
    }
}

class InMemoryPunchReminderConfigRepository(
    initial: PunchReminderConfig = PunchReminderConfig()
) : PunchReminderConfigRepository {
    private val flow = MutableStateFlow(initial)

    override fun observeConfig(): Flow<PunchReminderConfig> = flow.asStateFlow()

    override suspend fun getConfig(): PunchReminderConfig = flow.value

    override suspend fun saveConfig(config: PunchReminderConfig) {
        flow.value = config
    }
}
