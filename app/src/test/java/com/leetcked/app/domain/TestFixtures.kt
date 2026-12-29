package com.leetcked.app.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

internal class MutableClock(var now: Instant, private val offset: ZoneId = ZoneId.of("UTC")) : Clock() {
    override fun instant(): Instant = now
    override fun getZone(): ZoneId = offset
    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
}

internal fun accepted(at: Instant, id: String = "41") = Submission(id, "Two Sum", "two-sum", at)

internal class TestLocalState(initial: Settings = Settings(username = "developer", enabled = true)) : LocalState {
    private val settingsState = MutableStateFlow(initial)
    private val historyState = MutableStateFlow(LocalHistory())
    private val storedOwners = MutableStateFlow<Map<String, List<Submission>>>(emptyMap())

    override val settings = settingsState

    override fun history(username: String?) = combine(historyState, storedOwners) { history, submissions ->
        history.copy(
            completions = history.completions.filter { it.username == username },
            submissions = submissions[username].orEmpty(),
        )
    }

    override suspend fun readSettings() = settingsState.value

    override suspend fun readHistory(username: String?): LocalHistory = historyState.value.let {
        it.copy(
            completions = it.completions.filter { entry -> entry.username == username },
            submissions = storedOwners.value[username].orEmpty(),
        )
    }

    override suspend fun updateSettings(update: (Settings) -> Settings) {
        settingsState.value = update(settingsState.value)
    }

    override suspend fun storeVerification(
        username: String,
        submissions: List<Submission>,
        verified: VerificationResult.Verified?,
        now: Instant,
    ) {
        storedOwners.value = storedOwners.value + (username to submissions)
        if (verified != null) {
            val history = historyState.value
            val previous = history.completions.filterNot { it.username == username && it.date == verified.completion.date }
            historyState.value = history.copy(
                completions = previous + verified.completion,
                bypasses = history.bypasses.map { if (isBypassActive(it, now)) it.copy(expiresAt = now) else it },
            )
        }
    }

    override suspend fun addBypass(bypass: EmergencyBypass) {
        historyState.value = historyState.value.let { it.copy(bypasses = it.bypasses + bypass) }
    }

    override suspend fun setSelected(packageName: String, selected: Boolean, now: Instant) {
        val history = historyState.value
        historyState.value = history.copy(
            selectedPackages = if (selected) history.selectedPackages + packageName else history.selectedPackages - packageName,
        )
    }

    override suspend fun selectAll(packageNames: Set<String>, now: Instant) {
        historyState.value = historyState.value.let { it.copy(selectedPackages = it.selectedPackages + packageNames) }
    }

    override suspend fun clearSelection() {
        historyState.value = historyState.value.copy(selectedPackages = emptySet())
    }

    override suspend fun clearHistory() {
        historyState.value = LocalHistory()
        storedOwners.value = emptyMap()
    }
}
