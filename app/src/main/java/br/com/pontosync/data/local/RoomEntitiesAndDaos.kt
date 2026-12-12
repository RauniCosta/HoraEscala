package br.com.pontosync.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

@Entity(tableName = "punch_receipts")
data class PunchReceiptEntity(
    @PrimaryKey
    val nsr: String,
    val isoDate: String,
    val time: String,
    val employerName: String,
    val employerCnpj: String,
    val location: String,
    val employeeName: String,
    val employeeCpf: String,
    val inpi: String,
    val authHash: String,
    val source: String,
    val capturedAtEpochMillis: Long
)

@Entity(tableName = "pre_justifications")
data class PreJustificationEntity(
    @PrimaryKey
    val isoDate: String,
    val expectedType: String,
    val reason: String,
    val missingPunchesJson: String,
    val balanceReason: String,
    val updatedAtEpochMillis: Long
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

@Dao
interface PunchReceiptDao {
    @Query("SELECT * FROM punch_receipts ORDER BY isoDate DESC, time DESC, nsr DESC")
    fun observeAll(): Flow<List<PunchReceiptEntity>>

    @Query("SELECT * FROM punch_receipts ORDER BY isoDate DESC, time DESC, nsr DESC")
    suspend fun getAll(): List<PunchReceiptEntity>

    @Query("SELECT nsr FROM punch_receipts")
    suspend fun getAllNsrs(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PunchReceiptEntity>)

    @Query("DELETE FROM punch_receipts WHERE nsr = :nsr")
    suspend fun deleteByNsr(nsr: String)
}

@Dao
interface PreJustificationDao {
    @Query("SELECT * FROM pre_justifications ORDER BY isoDate ASC")
    fun observeAll(): Flow<List<PreJustificationEntity>>

    @Query("SELECT * FROM pre_justifications ORDER BY isoDate ASC")
    suspend fun getAll(): List<PreJustificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PreJustificationEntity)

    @Query("DELETE FROM pre_justifications WHERE isoDate = :isoDate")
    suspend fun deleteByIsoDate(isoDate: String)
}

@Database(
    entities = [
        TimeCardEntity::class,
        HolidayEntity::class,
        CompensationRequestEntity::class,
        PunchReceiptEntity::class,
        PreJustificationEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class PontoSyncDatabase : RoomDatabase() {
    abstract fun timeCardDao(): TimeCardDao
    abstract fun holidayDao(): HolidayDao
    abstract fun compensationDao(): CompensationDao
    abstract fun punchReceiptDao(): PunchReceiptDao
    abstract fun preJustificationDao(): PreJustificationDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `punch_receipts` (
                        `nsr` TEXT NOT NULL,
                        `isoDate` TEXT NOT NULL,
                        `time` TEXT NOT NULL,
                        `employerName` TEXT NOT NULL,
                        `employerCnpj` TEXT NOT NULL,
                        `location` TEXT NOT NULL,
                        `employeeName` TEXT NOT NULL,
                        `employeeCpf` TEXT NOT NULL,
                        `inpi` TEXT NOT NULL,
                        `authHash` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `capturedAtEpochMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`nsr`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pre_justifications` (
                        `isoDate` TEXT NOT NULL,
                        `expectedType` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `missingPunchesJson` TEXT NOT NULL,
                        `balanceReason` TEXT NOT NULL,
                        `updatedAtEpochMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`isoDate`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
