package br.com.pontosync.domain.repository

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.NextPunchReminder
import br.com.pontosync.domain.model.PreJustificationDraft
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.UserEmailProfile
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface TimeCardRepository {
    fun observeTimeCards(): Flow<List<TimeCardSheet>>
    suspend fun saveTimeCard(sheet: TimeCardSheet)
    suspend fun deleteTimeCard(referenceYearMonth: String)
    suspend fun extractAndParsePdfBytes(bytes: ByteArray): Result<TimeCardSheet>
}

interface HolidayRepository {
    fun observeHolidaysForYear(year: Int): Flow<List<Holiday>>
    suspend fun syncHolidaysIfNeeded(year: Int, stateUf: String = "SP", cityName: String = "Franca", forceRefresh: Boolean = false): Result<List<Holiday>>
    suspend fun getHolidayOnDate(isoDate: String): Holiday?
}

interface CompensationRepository {
    fun observeCompensations(): Flow<List<CompensationRequest>>
    suspend fun scheduleCompensation(request: CompensationRequest): Long
    suspend fun deleteCompensation(id: Long)
}

interface UserProfileRepository {
    fun observeProfile(): Flow<UserEmailProfile>
    suspend fun saveProfile(profile: UserEmailProfile)
}

/**
 * Persiste localmente até qual dia a 1ª quinzena de cada período do RH foi justificada,
 * evitando que a 2ª quinzena fique travada exigindo dias já enviados anteriormente.
 */
interface JustificationHistoryRepository {
    suspend fun getFirstFortnightCutoff(periodKey: String): LocalDate?
    suspend fun saveFirstFortnightCutoff(periodKey: String, cutoffDate: LocalDate)
    suspend fun clearFirstFortnightCutoff(periodKey: String)
}

interface PunchReceiptRepository {
    fun observeReceipts(): Flow<List<PunchReceipt>>
    suspend fun getAllReceipts(): List<PunchReceipt>
    suspend fun saveReceipts(receipts: List<PunchReceipt>): Int
    suspend fun deleteReceipt(nsr: String)
    suspend fun extractAndParsePdfBytes(
        bytes: ByteArray,
        source: PunchReceiptSource = PunchReceiptSource.PDF_IMPORT
    ): Result<List<PunchReceipt>>
}

interface PunchReminderConfigRepository {
    fun observeConfig(): Flow<PunchReminderConfig>
    suspend fun getConfig(): PunchReminderConfig
    suspend fun saveConfig(config: PunchReminderConfig)
}

/**
 * Contrato abstrato para agendamento de alertas no AlarmManager e envio de notificação de teste,
 * mantendo ViewModels 100% desacopladas do framework Android.
 */
interface PunchReminderController {
    suspend fun rescheduleNextReminder(): NextPunchReminder?
    fun cancelReminders()
    fun sendTestNotification()
}

interface PreJustificationRepository {
    fun observeDrafts(): Flow<List<PreJustificationDraft>>
    suspend fun getAllDrafts(): List<PreJustificationDraft>
    suspend fun saveDraft(draft: PreJustificationDraft)
    suspend fun deleteDraft(isoDate: String)
}
