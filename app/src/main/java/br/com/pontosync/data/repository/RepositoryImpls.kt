package br.com.pontosync.data.repository

import br.com.pontosync.data.local.CompensationDao
import br.com.pontosync.data.local.CompensationRequestEntity
import br.com.pontosync.data.local.HolidayDao
import br.com.pontosync.data.local.HolidayEntity
import br.com.pontosync.data.local.TimeCardDao
import br.com.pontosync.data.local.TimeCardEntity
import br.com.pontosync.data.pdf.PdfTextExtractor
import br.com.pontosync.data.remote.HolidayApiService
import br.com.pontosync.domain.model.CompensationRequest
import br.com.pontosync.domain.model.CompensationStatus
import br.com.pontosync.domain.model.Holiday
import br.com.pontosync.domain.model.HolidayScope
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.parser.EspelhoPontoTextParser
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.TimeCardRepository
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class TimeCardRepositoryImpl(
    private val timeCardDao: TimeCardDao,
    private val pdfTextExtractor: PdfTextExtractor,
    private val parser: EspelhoPontoTextParser,
    private val gson: Gson = Gson(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TimeCardRepository {

    override fun observeTimeCards(): Flow<List<TimeCardSheet>> {
        return timeCardDao.observeAll()
            .map { entities ->
                entities.mapNotNull { entity ->
                    runCatching {
                        gson.fromJson(entity.serializedJson, TimeCardSheet::class.java)
                    }.getOrNull()
                }
            }
            .flowOn(ioDispatcher)
    }

    override suspend fun saveTimeCard(sheet: TimeCardSheet) = withContext(ioDispatcher) {
        val json = gson.toJson(sheet)
        timeCardDao.upsert(
            TimeCardEntity(
                referenceYearMonth = sheet.referenceYearMonth,
                serializedJson = json,
                updatedAtEpochMillis = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteTimeCard(referenceYearMonth: String) = withContext(ioDispatcher) {
        timeCardDao.deleteByYearMonth(referenceYearMonth)
    }

    override suspend fun extractAndParsePdfBytes(bytes: ByteArray): Result<TimeCardSheet> =
        withContext(ioDispatcher) {
            pdfTextExtractor.extractText(bytes).fold(
                onSuccess = { rawText -> parser.parse(rawText) },
                onFailure = { error -> Result.failure(error) }
            )
        }
}

class HolidayRepositoryImpl(
    private val holidayDao: HolidayDao,
    private val apiService: HolidayApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : HolidayRepository {

    override fun observeHolidaysForYear(year: Int): Flow<List<Holiday>> {
        return holidayDao.observeByYear(year)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(ioDispatcher)
    }

    override suspend fun syncHolidaysIfNeeded(
        year: Int,
        stateUf: String,
        cityName: String,
        forceRefresh: Boolean
    ): Result<List<Holiday>> = withContext(ioDispatcher) {
        runCatching {
            val cached = holidayDao.getByYear(year)
            val now = System.currentTimeMillis()
            val oneYearMillis = TimeUnit.DAYS.toMillis(365)
            val isCacheValid = cached.isNotEmpty() &&
                cached.all { (now - it.syncedAtEpochMillis) < oneYearMillis }

            if (isCacheValid && !forceRefresh) {
                return@runCatching cached.map { it.toDomain() }
            }

            val remoteDtos = runCatching { apiService.fetchNationalHolidays() }.getOrDefault(emptyList())
            val remoteHolidays = remoteDtos.mapNotNull { dto ->
                val rawDate = dto.date?.trim() ?: return@mapNotNull null
                val normalizedDate = normalizeDateForYear(rawDate, year) ?: return@mapNotNull null
                val title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: "Feriado Nacional"
                Holiday(
                    date = normalizedDate,
                    name = title,
                    scope = HolidayScope.NATIONAL
                )
            }

            val mergedByDate = linkedMapOf<String, Holiday>()
            defaultHolidaysForYear(year, stateUf, cityName).forEach { holiday ->
                mergedByDate[holiday.date] = holiday
            }
            remoteHolidays.forEach { holiday ->
                mergedByDate[holiday.date] = holiday
            }

            val entities = mergedByDate.values.sortedBy { it.date }.map { domain ->
                HolidayEntity(
                    date = domain.date,
                    name = domain.name,
                    scope = domain.scope.name,
                    stateUf = domain.stateUf,
                    cityName = domain.cityName,
                    syncedYear = year,
                    syncedAtEpochMillis = now
                )
            }

            holidayDao.deleteByYear(year)
            holidayDao.insertAll(entities)
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getHolidayOnDate(isoDate: String): Holiday? = withContext(ioDispatcher) {
        holidayDao.getByDate(isoDate)?.toDomain()
    }

    private fun normalizeDateForYear(rawDate: String, targetYear: Int): String? {
        // Supports YYYY-MM-DD or DD/MM/YYYY or DD/MM
        val isoRegex = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")
        isoRegex.matchEntire(rawDate)?.let { match ->
            return "$targetYear-${match.groupValues[2]}-${match.groupValues[3]}"
        }
        val brFullRegex = Regex("""^(\d{2})/(\d{2})/(\d{4})$""")
        brFullRegex.matchEntire(rawDate)?.let { match ->
            return "$targetYear-${match.groupValues[2]}-${match.groupValues[1]}"
        }
        val brShortRegex = Regex("""^(\d{2})/(\d{2})$""")
        brShortRegex.matchEntire(rawDate)?.let { match ->
            return "$targetYear-${match.groupValues[2]}-${match.groupValues[1]}"
        }
        return null
    }

    private fun defaultHolidaysForYear(year: Int, stateUf: String, cityName: String): List<Holiday> {
        val list = mutableListOf(
            Holiday("$year-01-01", "Confraternização Universal", HolidayScope.NATIONAL),
            Holiday("$year-04-21", "Tiradentes", HolidayScope.NATIONAL),
            Holiday("$year-05-01", "Dia do Trabalhador", HolidayScope.NATIONAL),
            Holiday("$year-06-04", "Corpus Christi", HolidayScope.NATIONAL),
            Holiday("$year-09-07", "Independência do Brasil", HolidayScope.NATIONAL),
            Holiday("$year-10-12", "Nossa Senhora Aparecida", HolidayScope.NATIONAL),
            Holiday("$year-11-02", "Finados", HolidayScope.NATIONAL),
            Holiday("$year-11-15", "Proclamação da República", HolidayScope.NATIONAL),
            Holiday("$year-11-20", "Dia Nacional de Zumbi e da Consciência Negra", HolidayScope.NATIONAL),
            Holiday("$year-12-25", "Natal", HolidayScope.NATIONAL)
        )
        if (stateUf.equals("SP", ignoreCase = true)) {
            list.add(
                Holiday(
                    date = "$year-07-09",
                    name = "Revolução Constitucionalista de 1932",
                    scope = HolidayScope.STATE,
                    stateUf = "SP"
                )
            )
        }
        if (cityName.equals("Franca", ignoreCase = true)) {
            list.add(
                Holiday(
                    date = "$year-11-28",
                    name = "Aniversário da Fundação de Franca",
                    scope = HolidayScope.MUNICIPAL,
                    stateUf = "SP",
                    cityName = "Franca"
                )
            )
            list.add(
                Holiday(
                    date = "$year-12-08",
                    name = "Dia da Imaculada Conceição (Padroeira de Franca)",
                    scope = HolidayScope.MUNICIPAL,
                    stateUf = "SP",
                    cityName = "Franca"
                )
            )
        }
        return list
    }

    private fun HolidayEntity.toDomain(): Holiday = Holiday(
        date = date,
        name = name,
        scope = runCatching { HolidayScope.valueOf(scope) }.getOrDefault(HolidayScope.NATIONAL),
        stateUf = stateUf,
        cityName = cityName
    )
}

class CompensationRepositoryImpl(
    private val compensationDao: CompensationDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : CompensationRepository {

    override fun observeCompensations(): Flow<List<CompensationRequest>> {
        return compensationDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(ioDispatcher)
    }

    override suspend fun scheduleCompensation(request: CompensationRequest): Long =
        withContext(ioDispatcher) {
            compensationDao.insert(
                CompensationRequestEntity(
                    id = request.id,
                    targetDate = request.targetDate,
                    requestedMinutes = request.requestedMinutes,
                    justification = request.justification,
                    coordinatorEmail = request.coordinatorEmail,
                    status = request.status.name,
                    createdAtEpochMillis = request.createdAtEpochMillis
                )
            )
        }

    override suspend fun deleteCompensation(id: Long) = withContext(ioDispatcher) {
        compensationDao.deleteById(id)
    }

    private fun CompensationRequestEntity.toDomain(): CompensationRequest = CompensationRequest(
        id = id,
        targetDate = targetDate,
        requestedMinutes = requestedMinutes,
        justification = justification,
        coordinatorEmail = coordinatorEmail,
        status = runCatching { CompensationStatus.valueOf(status) }.getOrDefault(CompensationStatus.PENDING),
        createdAtEpochMillis = createdAtEpochMillis
    )
}
