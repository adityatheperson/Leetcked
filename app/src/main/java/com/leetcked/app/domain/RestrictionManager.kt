package com.leetcked.app.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class AccessibilityStatus(val enabled: Boolean = false, val connected: Boolean = false)

class RestrictionManager(
    local: LocalState,
    private val clock: Clock,
    private val zone: () -> ZoneId,
    private val essentialPackages: () -> Set<String>,
    private val accessibility: StateFlow<AccessibilityStatus>,
    scope: CoroutineScope,
) {
    private val engine = DailyVerificationEngine(clock)
    private val refreshes = MutableStateFlow(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<RestrictionState> = combine(
        local.settings.flatMapLatest { settings ->
            local.history(settings.username).map { settings to it }
        },
        accessibility,
        refreshes,
    ) { persisted, status, _ -> persisted to status }
        .flatMapLatest { (persisted, status) ->
            val (settings, history) = persisted
            flow {
                while (true) {
                    val current = evaluate(settings, history, status, clock.instant(), zone())
                    emit(current)
                    val next = listOfNotNull(
                        nextMidnight(current.today, current.zone),
                        current.completion?.expiresAt,
                        current.activeBypass?.expiresAt,
                    ).min()
                    delay(Duration.between(current.now, next).toMillis().coerceAtLeast(1))
                }
            }
        }.retryWhen { _, attempt ->
            // A failed local read must not leave a stale overlay over system navigation.
            emit(RestrictionState())
            delay(1_000L * (attempt + 1).coerceAtMost(60))
            true
        }.stateIn(scope, SharingStarted.Eagerly, RestrictionState())

    fun refresh() {
        refreshes.update { it + 1 }
    }

    fun shouldBlock(packageName: String): Boolean {
        val current = state.value
        if (!current.pending && current.completion == null && current.activeBypass == null) return false
        if (packageName !in current.selectedPackages || packageName in essentialPackages()) return false
        if (!current.ready || !current.settings.enabled || !accessibility.value.enabled) return false
        val username = current.settings.username ?: return false
        val now = clock.instant()
        val zone = zone()
        if (current.settings.remainingFor(packageName, localDate(now, zone)) > 0) return false
        if (current.history.any { engine.isCurrent(it, username, zone, now) }) return false
        return current.activeBypass?.let { isBypassActive(it, now) } != true
    }

    fun evaluate(
        settings: Settings,
        history: LocalHistory,
        accessibility: AccessibilityStatus,
        now: Instant = clock.instant(),
        zone: ZoneId = this.zone(),
    ): RestrictionState {
        val today = localDate(now, zone)
        val completion = settings.username?.let { username ->
            history.completions.firstOrNull { engine.isCurrent(it, username, zone, now) }
        }
        return RestrictionState(
            ready = true,
            settings = settings,
            selectedPackages = history.selectedPackages - essentialPackages(),
            accessibilityEnabled = accessibility.enabled,
            serviceConnected = accessibility.connected,
            today = today,
            zone = zone,
            now = now,
            completion = completion,
            activeBypass = if (completion == null) history.bypasses.firstOrNull { isBypassActive(it, now) } else null,
            bypassUsedToday = history.bypasses.any { bypassUsedOn(it, today, zone) },
            streak = calculateStreak(history.completions.map(DailyCompletion::date), today),
            history = history.completions,
            submissions = history.submissions,
        )
    }
}

internal fun isBypassActive(bypass: EmergencyBypass, now: Instant): Boolean =
    bypass.startedAt <= now && now < bypass.expiresAt

internal fun bypassUsedOn(bypass: EmergencyBypass, date: java.time.LocalDate, zone: ZoneId): Boolean =
    bypass.date == date || localDate(bypass.startedAt, zone) == date
