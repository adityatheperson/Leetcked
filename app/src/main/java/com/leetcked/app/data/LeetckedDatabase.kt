package com.leetcked.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "submissions", primaryKeys = ["username", "submissionId"])
data class SubmissionEntity(
    val username: String,
    val submissionId: String,
    val title: String,
    val titleSlug: String,
    val difficulty: String?,
    val submittedAtEpochSeconds: Long,
    val firstObservedAtEpochMillis: Long,
    val simulated: Boolean,
)

@Entity(tableName = "daily_completions", primaryKeys = ["username", "localDate"])
data class DailyCompletionEntity(
    val username: String,
    val localDate: String,
    val qualifyingSubmissionId: String,
    val completedAtEpochSeconds: Long,
    val verifiedAtEpochMillis: Long,
    val timezoneId: String,
    val expiresAtEpochMillis: Long,
)

@Entity(tableName = "problems", primaryKeys = ["titleSlug"])
data class ProblemEntity(
    val titleSlug: String,
    val title: String,
    val difficulty: String,
    val lastUpdatedAtEpochMillis: Long,
)

@Entity(tableName = "restricted_apps", primaryKeys = ["packageName"])
data class RestrictedAppEntity(val packageName: String, val addedAtEpochMillis: Long)

@Entity(tableName = "emergency_bypasses", primaryKeys = ["startedAtEpochMillis"])
data class EmergencyBypassEntity(
    val startedAtEpochMillis: Long,
    val expiresAtEpochMillis: Long,
    val localDate: String,
)

@Dao
interface LocalDao {
    @Query("SELECT * FROM daily_completions WHERE username = :username ORDER BY localDate DESC")
    fun observeCompletions(username: String?): Flow<List<DailyCompletionEntity>>

    @Query("SELECT * FROM daily_completions WHERE username = :username ORDER BY localDate DESC")
    suspend fun completions(username: String?): List<DailyCompletionEntity>

    @Query(
        """
        SELECT submissions.username, submissionId, submissions.title, submissions.titleSlug,
            COALESCE(submissions.difficulty, problems.difficulty) AS difficulty,
            submittedAtEpochSeconds, firstObservedAtEpochMillis, simulated
        FROM submissions LEFT JOIN problems ON submissions.titleSlug = problems.titleSlug
        WHERE username = :username ORDER BY submittedAtEpochSeconds DESC LIMIT 100
        """,
    )
    fun observeSubmissions(username: String?): Flow<List<SubmissionEntity>>

    @Query("SELECT * FROM submissions WHERE username = :username ORDER BY submittedAtEpochSeconds DESC LIMIT 100")
    suspend fun submissions(username: String?): List<SubmissionEntity>

    @Query("SELECT packageName FROM restricted_apps")
    fun observeSelected(): Flow<List<String>>

    @Query("SELECT packageName FROM restricted_apps")
    suspend fun selected(): List<String>

    @Query("SELECT * FROM emergency_bypasses ORDER BY startedAtEpochMillis DESC")
    fun observeBypasses(): Flow<List<EmergencyBypassEntity>>

    @Query("SELECT * FROM emergency_bypasses ORDER BY startedAtEpochMillis DESC")
    suspend fun bypasses(): List<EmergencyBypassEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubmissions(values: List<SubmissionEntity>)

    @Upsert
    suspend fun upsertCompletion(value: DailyCompletionEntity)

    @Upsert
    suspend fun upsertProblems(values: List<ProblemEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRestrictedApps(values: List<RestrictedAppEntity>)

    @Query("DELETE FROM restricted_apps WHERE packageName = :packageName")
    suspend fun deleteRestrictedApp(packageName: String)

    @Insert
    suspend fun insertBypass(value: EmergencyBypassEntity)

    @Query(
        "UPDATE emergency_bypasses SET expiresAtEpochMillis = :now WHERE " +
            "startedAtEpochMillis <= :now AND expiresAtEpochMillis > :now",
    )
    suspend fun endActiveBypass(now: Long)

    @Query("DELETE FROM daily_completions WHERE username = :username AND localDate = :date")
    suspend fun deleteCompletion(username: String, date: String)

    @Query("DELETE FROM submissions")
    suspend fun clearSubmissions()

    @Query("DELETE FROM daily_completions")
    suspend fun clearCompletions()

    @Query("DELETE FROM problems")
    suspend fun clearProblems()

    @Query("DELETE FROM restricted_apps")
    suspend fun clearRestrictedApps()

    @Query("DELETE FROM emergency_bypasses")
    suspend fun clearBypasses()
}

@Database(
    entities = [
        SubmissionEntity::class,
        DailyCompletionEntity::class,
        ProblemEntity::class,
        RestrictedAppEntity::class,
        EmergencyBypassEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class LeetckedDatabase : RoomDatabase() {
    abstract fun localDao(): LocalDao
}
