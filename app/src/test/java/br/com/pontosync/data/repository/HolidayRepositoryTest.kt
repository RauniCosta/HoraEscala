package br.com.pontosync.data.repository

import br.com.pontosync.data.local.HolidayDao
import br.com.pontosync.data.local.HolidayEntity
import br.com.pontosync.data.remote.HolidayApiDto
import br.com.pontosync.data.remote.HolidayApiService
import br.com.pontosync.domain.model.HolidayScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HolidayRepositoryTest {

    private class InMemoryHolidayDao : HolidayDao {
        val items = mutableListOf<HolidayEntity>()
        private val flow = MutableStateFlow<List<HolidayEntity>>(emptyList())

        override fun observeByYear(year: Int): Flow<List<HolidayEntity>> = flow

        override suspend fun getByYear(year: Int): List<HolidayEntity> =
            items.filter { it.syncedYear == year }

        override suspend fun getByDate(isoDate: String): HolidayEntity? =
            items.firstOrNull { it.date == isoDate }

        override suspend fun insertAll(holidays: List<HolidayEntity>) {
            holidays.forEach { entity ->
                items.removeAll { it.date == entity.date }
                items.add(entity)
            }
            flow.value = items.toList()
        }

        override suspend fun deleteByYear(year: Int) {
            items.removeAll { it.syncedYear == year }
            flow.value = items.toList()
        }
    }

    @Test
    fun `deve sincronizar feriados da API rodriguesfas e persistir no cache local Room`() = runTest {
        val dao = InMemoryHolidayDao()
        var apiCalls = 0
        val fakeApi = object : HolidayApiService {
            override suspend fun fetchNationalHolidays(): List<HolidayApiDto> {
                apiCalls++
                return listOf(
                    HolidayApiDto(date = "2026-09-07", title = "Independência do Brasil", type = "national"),
                    HolidayApiDto(date = "2026-11-15", title = "Proclamação da República", type = "national")
                )
            }
        }

        val repo = HolidayRepositoryImpl(
            holidayDao = dao,
            apiService = fakeApi,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler)
        )

        val result = repo.syncHolidaysIfNeeded(year = 2026, stateUf = "SP", cityName = "Franca")
        assertTrue(result.isSuccess)
        assertEquals(1, apiCalls)

        // Deve conter os feriados vindos da API + feriados estaduais/municipais (SP / Franca)
        val independence = repo.getHolidayOnDate("2026-09-07")
        assertNotNull(independence)
        assertEquals(HolidayScope.NATIONAL, independence?.scope)

        val revolucaoSp = repo.getHolidayOnDate("2026-07-09")
        assertNotNull(revolucaoSp)
        assertEquals(HolidayScope.STATE, revolucaoSp?.scope)

        val francaAnniversary = repo.getHolidayOnDate("2026-11-28")
        assertNotNull(francaAnniversary)
        assertEquals(HolidayScope.MUNICIPAL, francaAnniversary?.scope)

        // Segunda chamada sem forceRefresh deve usar cache anual sem chamar API novamente
        val cachedResult = repo.syncHolidaysIfNeeded(year = 2026, stateUf = "SP", cityName = "Franca", forceRefresh = false)
        assertTrue(cachedResult.isSuccess)
        assertEquals(1, apiCalls)
    }
}
