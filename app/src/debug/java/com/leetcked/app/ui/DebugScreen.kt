package com.leetcked.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.leetcked.app.domain.DebugControls
import com.leetcked.app.domain.DebugScenario
import com.leetcked.app.domain.RestrictionState
import com.leetcked.app.domain.VerificationUiState
import kotlinx.coroutines.launch
import java.time.Instant

@Composable
internal fun DebugScreen(
    controls: DebugControls,
    state: RestrictionState,
    verification: VerificationUiState,
    now: Instant,
    onVerify: () -> Unit,
) {
    val scenario by controls.scenario.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val expiry = state.completion?.expiresAt ?: state.activeBypass?.expiresAt
    val status = when {
        state.settings.username == null -> "Not configured"
        !state.settings.enabled -> "Restrictions disabled"
        !state.accessibilityEnabled -> "Accessibility disabled"
        state.completion != null -> "Unlocked"
        state.activeBypass != null -> "Emergency access"
        state.locked -> "Locked"
        else -> "Ready"
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeading("Development tools")
        LineNotice(
            "Debug simulations use this build’s isolated storage. Select a scenario, then verify from here, Home or the blocking screen.",
            tint = Warning,
        )
        PanelBox {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Restrictions · $status", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Accessibility · ${if (state.serviceConnected) "Connected" else "Disconnected"}",
                    color = Secondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("Timezone · ${state.zone.id}", color = Secondary, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Current time · ${now.dateTimeLabel(state.zone)}",
                    color = Secondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Expiration · ${expiry?.dateTimeLabel(state.zone) ?: "None"}",
                    color = Secondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        SectionHeading("Verification scenario")
        DebugScenario.entries.forEach { option ->
            val label = when (option) {
                DebugScenario.LIVE -> "LeetCode provider"
                DebugScenario.EASY -> "Simulate accepted Easy problem"
                DebugScenario.MEDIUM -> "Simulate accepted Medium problem"
                DebugScenario.HARD -> "Simulate accepted Hard problem"
                DebugScenario.NONE -> "Simulate no accepted submissions"
                DebugScenario.YESTERDAY -> "Simulate yesterday’s submission"
                DebugScenario.OFFLINE -> "Simulate network failure"
                DebugScenario.RATE_LIMITED -> "Simulate rate limiting"
            }
            SecondaryAction(
                if (option == scenario) "$label · selected" else label,
                { controls.setScenario(option) },
                icon = Symbol.Check.takeIf { option == scenario },
            )
        }
        PrimaryAction(
            if (verification.inProgress) "Checking submissions…" else "Verify Solution",
            onVerify,
            enabled = state.settings.username != null && verification.cooldownUntil?.isAfter(now) != true,
            loading = verification.inProgress,
            icon = Symbol.Check,
        )
        verificationFeedback(verification, state.completion != null)?.let {
            LineNotice(it.message, tint = it.tint, icon = it.icon)
        }
        SectionHeading("Time and local state")
        SecondaryAction("Reset today’s completion", { scope.launch { controls.resetToday() } })
        SecondaryAction("Simulate daily expiration", controls::simulateExpiration)
        SecondaryAction("Reset emergency access", { scope.launch { controls.resetBypass() } })
    }
}
