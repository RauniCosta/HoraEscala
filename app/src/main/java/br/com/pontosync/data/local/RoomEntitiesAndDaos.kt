package br.com.pontosync.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "time_cards")
data class TimeCardEntity(
    @PrimaryKey
    val referenceYearMonth: String,
    val serializedJson: String,
    val updatedAtEpochMillis: Long
)

@Entity(tableName = "holidays")
data class HolidayEntity(
    @PrimaryKey
    val date: String, // YYYY-MM-DD
    val name: String,
    val scope: String,
    val stateUf: String?,
    val cityName: String?,
    val syncedYear: Int,
    val syncedAtEpochMillis: Long
)

@Entity(tableName = "compensation_requests")
data class CompensationRequestEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val targetDate: String,
    val requestedMinutes: Int,
    val justification: String,
    val coordinatorEmail: String,
    val status: String,
    val createdAtEpochMillis: Long
)

@Dao
interface TimeCardDao {
    @Query("SELECT * FROM time_cards ORDER BY referenceYearMonth ASC")
    fun observeAll(): Flow<List<TimeCardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TimeCardEntity)

    @Query("DELETE FROM time_cards WHERE referenceYearMonth = :yearMonth")
    suspend fun deleteByYearMonth(yearMonth: String)
}

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holidays WHERE syncedYear = :year ORDER BY date ASC")
    fun observeByYear(year: Int): Flow<List<HolidayEntity>>

    @Query("SELECT * FROM holidays WHERE syncedYear = :year ORDER BY date ASC")
    suspend fun getByYear(year: Int): List<HolidayEntity>

    @Query("SELECT * FROM holidays WHERE date = :isoDate LIMIT 1")
    suspend fun getByDate(isoDate: String): HolidayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(holidays: List<HolidayEntity>)

    @Query("DELETE FROM holidays WHERE syncedYear = :year")
    suspend fun deleteByYear(year: Int)
}

@Dao
interface CompensationDao {
    @Query("SELECT * FROM compensation_requests ORDER BY targetDate ASC")
    fun observeAll(): Flow<List<CompensationRequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CompensationRequestEntity): Long

    @Query("DELETE FROM compensation_requests WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [
        TimeCardEntity::class,
        HolidayEntity::class,
        CompensationRequestEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PontoSyncDatabase : RoomDatabase() {
    abstract fun timeCardDao(): TimeCardDao
    abstract fun holidayDao(): HolidayDao
    abstract fun compensationDao(): CompensationDao
}
