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

@Dao
interface CompletionDao {
    @Query("SELECT * FROM completions ORDER BY completedAt DESC, id DESC")
    fun observeAll(): Flow<List<Completion>>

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

    @Insert suspend fun insert(note: ExerciseNote)

    @Delete suspend fun delete(note: ExerciseNote)
}

@Database(
    entities = [Completion::class, StrengthSession::class, StrengthSetLog::class, ExerciseNote::class],
    version = SnackLoopDatabase.VERSION,
    exportSchema = false
)
abstract class SnackLoopDatabase : RoomDatabase() {
    abstract fun completionDao(): CompletionDao
    abstract fun strengthDao(): StrengthDao
    abstract fun exerciseNoteDao(): ExerciseNoteDao

    companion object {
        const val VERSION = 7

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

        @Volatile private var instance: SnackLoopDatabase? = null
        fun get(context: Context): SnackLoopDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, SnackLoopDatabase::class.java, "snackloop.db")
                .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build().also { instance = it }
        }
    }
}
