package ca.tommysanterre.snackloop

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "completions")
data class Completion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String,
    val amount: Int,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "strength_sessions")
data class StrengthSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: String,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val note: String = ""
)

@Entity(
    tableName = "strength_set_logs",
    indices = [Index("sessionId")]
)
data class StrengthSetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val stepIndex: Int,
    val exerciseId: String,
    val setNumber: Int,
    val amount: Int,
    val setting: String,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exercise_notes",
    indices = [Index("exerciseId"), Index("sessionId")]
)
data class ExerciseNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String,
    val exerciseName: String,
    val sessionId: Long? = null,
    val setting: String = "",
    val note: String,
    val createdAt: Long = System.currentTimeMillis()
)

const val CARDIO_SOURCE_HEALTH_CONNECT = "health_connect"
const val CARDIO_SOURCE_MANUAL = "manual"

@Entity(
    tableName = "cardio_sessions",
    indices = [Index(value = ["externalId"], unique = true)]
)
data class CardioSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val externalId: String? = null,
    val source: String = CARDIO_SOURCE_MANUAL,
    val activityType: String,
    val title: String = "",
    val startedAt: Long,
    val endedAt: Long,
    val durationMinutes: Int,
    val avgBpm: Int? = null,
    val maxBpm: Int? = null,
    val distanceMeters: Int? = null,
    val caloriesKcal: Int? = null,
    val speedSetting: String = "",
    val inclinePercent: String = "",
    val effort: String = "",
    val note: String = ""
)

@Dao
interface CompletionDao {
    @Query("SELECT * FROM completions ORDER BY completedAt DESC, id DESC")
    fun observeAll(): Flow<List<Completion>>

    @Query("SELECT * FROM completions ORDER BY completedAt ASC, id ASC")
    suspend fun allCompletions(): List<Completion>

    @Insert suspend fun insert(completion: Completion)

    @Query("SELECT * FROM completions ORDER BY completedAt DESC, id DESC LIMIT 1")
    suspend fun last(): Completion?

    @Delete suspend fun delete(completion: Completion)
}

@Dao
interface StrengthDao {
    @Query("SELECT * FROM strength_sessions ORDER BY startedAt DESC, id DESC")
    fun observeSessions(): Flow<List<StrengthSession>>

    @Query("SELECT * FROM strength_set_logs ORDER BY completedAt ASC, id ASC")
    fun observeSetLogs(): Flow<List<StrengthSetLog>>

    @Query("SELECT * FROM strength_sessions WHERE finishedAt IS NOT NULL ORDER BY startedAt ASC, id ASC")
    suspend fun completedSessions(): List<StrengthSession>

    @Query("SELECT * FROM strength_set_logs WHERE sessionId = :sessionId ORDER BY stepIndex ASC, id ASC")
    suspend fun setLogsForSession(sessionId: Long): List<StrengthSetLog>

    @Insert suspend fun insertSession(session: StrengthSession): Long

    @Query("UPDATE strength_sessions SET startedAt = :startedAt WHERE id = :sessionId")
    suspend fun updateSessionStart(sessionId: Long, startedAt: Long)

    @Query("UPDATE strength_sessions SET finishedAt = :finishedAt, note = :note WHERE id = :sessionId")
    suspend fun finishSession(sessionId: Long, finishedAt: Long, note: String)

    @Query("DELETE FROM strength_set_logs WHERE sessionId = :sessionId")
    suspend fun deleteSetLogsForSession(sessionId: Long)

    @Query("DELETE FROM strength_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Transaction
    suspend fun abandonSession(sessionId: Long) {
        deleteSetLogsForSession(sessionId)
        deleteSessionById(sessionId)
    }

    @Insert suspend fun insertSetLog(log: StrengthSetLog)

    @Query("SELECT * FROM strength_set_logs WHERE sessionId = :sessionId ORDER BY stepIndex DESC, id DESC LIMIT 1")
    suspend fun lastSetLogForSession(sessionId: Long): StrengthSetLog?

    @Delete suspend fun deleteSetLog(log: StrengthSetLog)
}

@Dao
interface ExerciseNoteDao {
    @Query("SELECT * FROM exercise_notes ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<ExerciseNote>>

    @Query("SELECT * FROM exercise_notes ORDER BY createdAt ASC, id ASC")
    suspend fun allNotes(): List<ExerciseNote>

    @Query("SELECT * FROM exercise_notes WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    suspend fun notesForSession(sessionId: Long): List<ExerciseNote>

    @Insert suspend fun insert(note: ExerciseNote)

    @Delete suspend fun delete(note: ExerciseNote)
}

@Dao
interface CardioDao {
    @Query("SELECT * FROM cardio_sessions ORDER BY startedAt DESC, id DESC")
    fun observeAll(): Flow<List<CardioSession>>

    @Query("SELECT * FROM cardio_sessions ORDER BY startedAt ASC, id ASC")
    suspend fun allSessions(): List<CardioSession>

    @Query("SELECT * FROM cardio_sessions WHERE externalId = :externalId LIMIT 1")
    suspend fun findByExternalId(externalId: String): CardioSession?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(session: CardioSession): Long

    @Query(
        """
        UPDATE cardio_sessions
        SET activityType = :activityType,
            title = :title,
            startedAt = :startedAt,
            endedAt = :endedAt,
            durationMinutes = :durationMinutes,
            avgBpm = :avgBpm,
            maxBpm = :maxBpm,
            distanceMeters = :distanceMeters,
            caloriesKcal = :caloriesKcal
        WHERE externalId = :externalId
        """
    )
    suspend fun updateFromSync(
        externalId: String,
        activityType: String,
        title: String,
        startedAt: Long,
        endedAt: Long,
        durationMinutes: Int,
        avgBpm: Int?,
        maxBpm: Int?,
        distanceMeters: Int?,
        caloriesKcal: Int?
    )

    @Query(
        """
        UPDATE cardio_sessions
        SET speedSetting = :speedSetting,
            inclinePercent = :inclinePercent,
            effort = :effort,
            note = :note
        WHERE id = :sessionId
        """
    )
    suspend fun updateDetails(
        sessionId: Long,
        speedSetting: String,
        inclinePercent: String,
        effort: String,
        note: String
    )

    @Query("DELETE FROM cardio_sessions WHERE id = :sessionId")
    suspend fun deleteById(sessionId: Long)
}

@Database(
    entities = [
        Completion::class,
        StrengthSession::class,
        StrengthSetLog::class,
        ExerciseNote::class,
        CardioSession::class
    ],
    version = SnackLoopDatabase.VERSION,
    exportSchema = false
)
abstract class SnackLoopDatabase : RoomDatabase() {
    abstract fun completionDao(): CompletionDao
    abstract fun strengthDao(): StrengthDao
    abstract fun exerciseNoteDao(): ExerciseNoteDao
    abstract fun cardioDao(): CardioDao

    companion object {
        const val DATABASE_NAME = "snackloop.db"
        const val VERSION = 8

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `strength_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `templateId` TEXT NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `finishedAt` INTEGER,
                        `note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `strength_set_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` INTEGER NOT NULL,
                        `stepIndex` INTEGER NOT NULL,
                        `exerciseId` TEXT NOT NULL,
                        `setNumber` INTEGER NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `setting` TEXT NOT NULL,
                        `completedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_strength_set_logs_sessionId` ON `strength_set_logs` (`sessionId`)"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exercise_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `exerciseId` TEXT NOT NULL,
                        `exerciseName` TEXT NOT NULL,
                        `sessionId` INTEGER,
                        `setting` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_exercise_notes_exerciseId` ON `exercise_notes` (`exerciseId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_exercise_notes_sessionId` ON `exercise_notes` (`sessionId`)"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cardio_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `externalId` TEXT,
                        `source` TEXT NOT NULL,
                        `activityType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `endedAt` INTEGER NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `avgBpm` INTEGER,
                        `maxBpm` INTEGER,
                        `distanceMeters` INTEGER,
                        `caloriesKcal` INTEGER,
                        `speedSetting` TEXT NOT NULL,
                        `inclinePercent` TEXT NOT NULL,
                        `effort` TEXT NOT NULL,
                        `note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_cardio_sessions_externalId` ON `cardio_sessions` (`externalId`)"
                )
            }
        }

        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8
        )

        internal fun migrationEdges(): List<MigrationEdge> =
            MIGRATIONS.map { MigrationEdge(it.startVersion, it.endVersion) }

        @Volatile private var instance: SnackLoopDatabase? = null

        internal fun existingOpenInstance(): SnackLoopDatabase? =
            instance?.takeIf { it.isOpen }

        fun get(context: Context): SnackLoopDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                SnackLoopDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(*MIGRATIONS)
                .build()
                .also { instance = it }
        }

        internal fun closeAndClearInstance() = synchronized(this) {
            instance?.let { db ->
                runCatching { db.close() }
            }
            instance = null
        }
    }
}
