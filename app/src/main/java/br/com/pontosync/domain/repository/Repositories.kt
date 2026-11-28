package br.com.pontosync.domain.repository

import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.model.UserEmailProfile
import kotlinx.coroutines.flow.Flow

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
