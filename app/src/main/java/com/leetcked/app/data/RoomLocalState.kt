package com.leetcked.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.leetcked.app.domain.AppLimit
import androidx.room.withTransaction
import com.leetcked.app.domain.DailyCompletion
import com.leetcked.app.domain.Difficulty
import com.leetcked.app.domain.EmergencyBypass
import com.leetcked.app.domain.LocalHistory
import com.leetcked.app.domain.LocalState
import com.leetcked.app.domain.Settings
import com.leetcked.app.domain.Submission
import com.leetcked.app.domain.VerificationResult
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class RoomLocalState(
    private val database: LeetckedDatabase,
    private val preferences: DataStore<Preferences>,
) : LocalState {
    private val dao = database.localDao()

    override val settings: Flow<Settings> = preferences.data.map(::settingsFrom)

    override fun history(username: String?): Flow<LocalHistory> = combine(
        dao.observeCompletions(username),
        dao.observeSubmissions(username),
        dao.observeSelected(),
        dao.observeBypasses(),
    ) { completions, submissions, selections, bypasses ->
        LocalHistory(
            completions.map(DailyCompletionEntity::toDomain),
            submissions.map(SubmissionEntity::toDomain),
            selections.toSet(),
            bypasses.map(EmergencyBypassEntity::toDomain),
        )
    }

    override suspend fun readSettings(): Settings = settings.first()

    override suspend fun readHistory(username: String?): LocalHistory = database.withTransaction {
        LocalHistory(
            completions = dao.completions(username).map(DailyCompletionEntity::toDomain),
            submissions = dao.submissions(username).map(SubmissionEntity::toDomain),
            selectedPackages = dao.selected().toSet(),
            bypasses = dao.bypasses().map(EmergencyBypassEntity::toDomain),
        )
    }

    override suspend fun updateSettings(update: (Settings) -> Settings) {
        preferences.edit { values ->
            val config = update(settingsFrom(values))
            config.username?.let { values[Keys.Username] = it } ?: values.remove(Keys.Username)
            values[Keys.Enabled] = config.enabled
            values[Keys.Onboarded] = config.onboardingComplete
            config.lastSync?.let { values[Keys.LastSync] = it.toEpochMilli() } ?: values.remove(Keys.LastSync)
            values[Keys.Limits] = config.limits.map { (pkg, limit) ->
                "$pkg:${limit.minutes}:${limit.day}:${limit.used}"
            }.toSet()
            values[Keys.Allowance] = config.allowanceMinutes.toLong()
            values[Keys.UsageDay] = config.usageDay.toLong()
            values[Keys.Used] = config.usedMillis.toLong()
            values[Keys.Revision] = config.accountRevision
        }
    }

    override suspend fun storeVerification(
        username: String,
        submissions: List<Submission>,
        verified: VerificationResult.Verified?,
        now: Instant,
    ) {
        database.withTransaction {
            dao.upsertProblems(submissions.mapNotNull { submission ->
                val difficulty = submission.difficulty?.takeUnless { submission.simulated } ?: return@mapNotNull null
                ProblemEntity(submission.titleSlug, submission.title, difficulty.name, now.toEpochMilli())
            })
            dao.insertSubmissions(submissions.map { it.toEntity(username, now) })
            if (verified != null) {
                dao.upsertCompletion(verified.completion.toEntity())
                dao.endActiveBypass(now.toEpochMilli())
            }
        }
    }

    override suspend fun addBypass(bypass: EmergencyBypass) {
        dao.insertBypass(
            EmergencyBypassEntity(bypass.startedAt.toEpochMilli(), bypass.expiresAt.toEpochMilli(), bypass.date.toString()),
        )
    }

    override suspend fun setSelected(packageName: String, selected: Boolean, now: Instant) {
        if (selected) {
            dao.insertRestrictedApps(listOf(RestrictedAppEntity(packageName, now.toEpochMilli())))
        } else {
            dao.deleteRestrictedApp(packageName)
        }
    }

    override suspend fun selectAll(packageNames: Set<String>, now: Instant) {
        dao.insertRestrictedApps(packageNames.map { RestrictedAppEntity(it, now.toEpochMilli()) })
    }

    override suspend fun clearSelection() = dao.clearRestrictedApps()

    override suspend fun clearHistory() {
        database.withTransaction {
            dao.clearSubmissions()
            dao.clearCompletions()
            dao.clearProblems()
            dao.clearRestrictedApps()
            dao.clearBypasses()
        }
    }

    internal suspend fun resetCompletion(username: String, date: LocalDate) = dao.deleteCompletion(username, date.toString())

    internal suspend fun resetBypass() = dao.clearBypasses()

    private fun settingsFrom(values: Preferences) = Settings(
        username = values[Keys.Username],
        enabled = values[Keys.Enabled] ?: false,
        onboardingComplete = values[Keys.Onboarded] ?: false,
        lastSync = values[Keys.LastSync]?.let(Instant::ofEpochMilli),
        limits = values[Keys.Limits].orEmpty().associate { row ->
            val (pkg, minutes, day, used) = row.split(':')
            pkg to AppLimit(minutes.toInt(), day.toLong(), used.toLong())
        },
        allowanceMinutes = (values[Keys.Allowance] ?: 0).toInt().coerceIn(0, 1440),
        usageDay = values[Keys.UsageDay] ?: Long.MIN_VALUE,
        usedMillis = values[Keys.Used] ?: 0,
        accountRevision = values[Keys.Revision] ?: 0,
    )

    private object Keys {
        val Username = stringPreferencesKey("leetcode_username")
        val Enabled = booleanPreferencesKey("restrictions_enabled")
        val Onboarded = booleanPreferencesKey("onboarding_completed")
        val LastSync = longPreferencesKey("last_successful_sync")
        val Limits = stringSetPreferencesKey("appLimits")
        val Allowance = longPreferencesKey("allowanceMinutes")
        val UsageDay = longPreferencesKey("usageDay")
        val Used = longPreferencesKey("usedMillis")
        val Revision = longPreferencesKey("account_revision")
    }
}

private fun DailyCompletionEntity.toDomain() = DailyCompletion(
    username,
    LocalDate.parse(localDate),
    qualifyingSubmissionId,
    Instant.ofEpochSecond(completedAtEpochSeconds),
    Instant.ofEpochMilli(verifiedAtEpochMillis),
    ZoneId.of(timezoneId),
    Instant.ofEpochMilli(expiresAtEpochMillis),
)

private fun DailyCompletion.toEntity() = DailyCompletionEntity(
    username,
    date.toString(),
    submissionId,
    submittedAt.epochSecond,
    verifiedAt.toEpochMilli(),
    zone.id,
    expiresAt.toEpochMilli(),
)

private fun SubmissionEntity.toDomain() = Submission(
    submissionId,
    title,
    titleSlug,
    Instant.ofEpochSecond(submittedAtEpochSeconds),
    difficulty?.let(Difficulty::valueOf),
    simulated,
)

private fun Submission.toEntity(username: String, now: Instant) = SubmissionEntity(
    username,
    id,
    title,
    titleSlug,
    difficulty?.name,
    submittedAt.epochSecond,
    now.toEpochMilli(),
    simulated,
)

private fun EmergencyBypassEntity.toDomain() = EmergencyBypass(
    Instant.ofEpochMilli(startedAtEpochMillis),
    Instant.ofEpochMilli(expiresAtEpochMillis),
    LocalDate.parse(localDate),
)
