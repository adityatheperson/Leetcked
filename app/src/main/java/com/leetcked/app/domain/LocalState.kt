package com.leetcked.app.domain

import java.time.Instant
import kotlinx.coroutines.flow.Flow

data class LocalHistory(
    val completions: List<DailyCompletion> = emptyList(),
    val submissions: List<Submission> = emptyList(),
    val selectedPackages: Set<String> = emptySet(),
    val bypasses: List<EmergencyBypass> = emptyList(),
)

interface LocalState {
    val settings: Flow<Settings>
    fun history(username: String?): Flow<LocalHistory>
    suspend fun readSettings(): Settings
    suspend fun readHistory(username: String?): LocalHistory
    suspend fun updateSettings(update: (Settings) -> Settings)
    suspend fun storeVerification(username: String, submissions: List<Submission>, verified: VerificationResult.Verified?, now: Instant)
    suspend fun addBypass(bypass: EmergencyBypass)
    suspend fun setSelected(packageName: String, selected: Boolean, now: Instant)
    suspend fun selectAll(packageNames: Set<String>, now: Instant)
    suspend fun clearSelection()
    suspend fun clearHistory()
}
