package com.leetcked.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.leetcked.app.domain.RestrictionState
import com.leetcked.app.domain.Submission
import com.leetcked.app.domain.VerificationResult
import com.leetcked.app.domain.VerificationUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun HomeScreen(
    state: RestrictionState,
    verification: VerificationUiState,
    now: Instant,
    simulated: Boolean,
    onVerify: () -> Unit,
    onOpenLeetCode: () -> Unit,
    onOpenProblem: (String) -> Unit,
    onManageApps: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenSettings: () -> Unit,
    onEmergency: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val completion = state.completion?.takeIf { it.expiresAt > now }
    val unlocked = completion != null
    val timed = state.pending && state.selectedPackages.any { state.remainingFor(it) > 0 }
    val bypass = state.activeBypass?.takeIf { it.expiresAt > now }
    val nextMidnight = state.today.plusDays(1).atStartOfDay(state.zone).toInstant()
    val reset = completion?.expiresAt?.let { minOf(it, nextMidnight) } ?: nextMidnight
    val submission = state.submissions.firstOrNull { it.id == completion?.submissionId }
    val cooldown = verification.cooldownUntil?.takeIf { it > now }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Brand(compact = true)
            Badge(
                "${state.streak.current} ${if (state.streak.current == 1) "day" else "days"}",
                Orange,
                Symbol.Flame,
            )
        }
        if (simulated) Badge("Debug simulation", Warning, Symbol.Code)
        val dateLabel = DateTimeFormatter.ofPattern("EEE, MMM d").format(state.today)
        PanelBox {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("DAILY GOAL", style = MaterialTheme.typography.labelSmall, color = Secondary)
                    Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = Secondary)
                }
                LockDial(unlocked)
                Text(
                    if (unlocked) "Day Unlocked" else if (timed) "Time remaining" else "Day Locked",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (unlocked) Mint else WarmWhite,
                )
                Text(
                    if (unlocked) "1 / 1 problems solved" else "0 / 1 problems solved",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unlocked) Mint else Orange,
                    fontFamily = FontFamily.Monospace,
                )
                if (!unlocked) {
                    Text(
                        if (timed) {
                            val available = state.selectedPackages.count { state.remainingFor(it) > 0 }
                            "$available of ${state.selectedPackages.size} apps have time left. See Apps for limits."
                        } else "Complete one LeetCode problem to unlock your apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Secondary,
                        textAlign = TextAlign.Center,
                    )
                }
                AnimatedVisibility(visible = unlocked, enter = fadeIn()) {
                    if (completion != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                submission?.title ?: "Accepted solution",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                submission?.difficulty?.let { DifficultyBadge(it) }
                                Text(
                                    "Accepted at ${completion.submittedAt.timeLabel(state.zone)}",
                                    color = Secondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (submission?.simulated == true) Badge("Simulated submission", Warning)
                        }
                    }
                }
            }
        }
        if (verification.inProgress || !unlocked) {
            PrimaryAction(
                text = if (verification.inProgress) "Checking submissions…" else "Verify Solution",
                onClick = onVerify,
                enabled = state.settings.username != null && cooldown == null,
                loading = verification.inProgress,
                icon = Symbol.Check,
            )
        }
        val feedback = verificationFeedback(verification, unlocked)
        if (feedback != null && !verification.inProgress && !(unlocked && verification.result is VerificationResult.Verified)) {
            LineNotice(feedback.message, tint = feedback.tint, icon = feedback.icon)
        }
        if (cooldown != null && !verification.inProgress && !unlocked) {
            Text(
                "Try again in ${countdown(now, cooldown, seconds = true)}",
                color = Secondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        SecondaryAction("Open LeetCode", onOpenLeetCode, icon = Symbol.External)

        when {
            !state.accessibilityEnabled || !state.serviceConnected -> {
                val text = if (!state.accessibilityEnabled) {
                    "Accessibility is off. Leetcked cannot enforce app restrictions."
                } else {
                    "The accessibility service is disconnected. App restrictions may be inactive."
                }
                StatusAction(text, "Settings", onOpenSettings, Warning)
            }
            !state.settings.enabled -> {
                StatusAction("App restrictions are turned off.", "Settings", onOpenSettings, Warning)
            }
            state.selectedPackages.isEmpty() -> {
                StatusAction("Select apps to start using restrictions.", "Choose apps", onManageApps, Warning)
            }
        }
        if (bypass != null) {
            LineNotice(
                "Emergency access ends in ${countdown(now, bypass.expiresAt, seconds = true)}.",
                tint = Warning,
                icon = Symbol.Clock,
            )
        }
        PanelBox {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat(
                        if (unlocked || bypass != null) "Apps unlocked" else "Apps selected",
                        state.selectedPackages.size.toString(),
                        Modifier.weight(1f),
                        Symbol.Apps,
                    )
                    Stat("Daily reset", countdown(now, reset), Modifier.weight(1f), Symbol.Clock)
                }
                HorizontalDivider(color = Divider)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("Current streak", dayCount(state.streak.current), Modifier.weight(1f), Symbol.Flame, Orange)
                    Stat("Longest streak", dayCount(state.streak.longest), Modifier.weight(1f), Symbol.Activity)
                }
            }
        }
        state.history.maxOfOrNull { it.verifiedAt }?.let { lastVerified ->
            Text(
                "Last verified ${lastVerified.dateTimeLabel(state.zone)}",
                style = MaterialTheme.typography.bodySmall,
                color = Secondary,
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionHeading("Recently accepted", Modifier.weight(1f))
            TextButton(onClick = onOpenActivity) { Text("View activity") }
        }
        PanelBox {
            if (state.submissions.isEmpty()) {
                EmptyState("No recent submissions", "Accepted solutions appear here after verification.", Symbol.Code)
            } else {
                Column {
                    state.submissions.take(3).forEachIndexed { index, entry ->
                        if (index > 0) HorizontalDivider(color = Divider)
                        SubmissionRow(entry, state.zone, entry.id == completion?.submissionId, onOpenProblem)
                    }
                }
            }
        }
        if (state.locked && !state.bypassUsedToday && state.selectedPackages.isNotEmpty()) {
            TextButton(onClick = onEmergency, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Emergency Access")
            }
        }
    }
}

@Composable
private fun StatusAction(text: String, action: String, onClick: () -> Unit, tint: Color) {
    Row(
        Modifier.fillMaxWidth().background(tint.copy(alpha = .08f), ControlShape).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Glyph(Symbol.Alert, Modifier.size(16.dp), tint)
        Text(text, Modifier.weight(1f), color = tint, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onClick) { Text(action) }
    }
}

@Composable
internal fun SubmissionRow(
    submission: Submission,
    zone: ZoneId,
    verified: Boolean,
    onOpen: (String) -> Unit,
) {
    val mayOpen = Regex("^[a-z0-9-]+$").matches(submission.titleSlug)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = mayOpen) { onOpen(submission.titleSlug) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Glyph(Symbol.Check, Modifier.size(18.dp), Mint)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(submission.title, style = MaterialTheme.typography.titleSmall)
            Text(
                submission.submittedAt.dateTimeLabel(zone),
                style = MaterialTheme.typography.bodySmall,
                color = Secondary,
            )
            Text(
                when {
                    submission.simulated && verified -> "Simulated · Verified day"
                    submission.simulated -> "Simulated · Accepted"
                    verified -> "Accepted · Verified day"
                    else -> "Accepted"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (submission.simulated) Warning else Mint,
            )
        }
        submission.difficulty?.let { DifficultyBadge(it) }
        if (mayOpen) Glyph(Symbol.External, Modifier.size(16.dp), Secondary, "Open problem on LeetCode")
    }
}

internal data class VerificationFeedback(val message: String, val tint: Color, val icon: Symbol)

internal fun verificationFeedback(verification: VerificationUiState, currentCompletion: Boolean): VerificationFeedback? =
    when (val result = verification.result) {
        is VerificationResult.Verified -> successFeedback(currentCompletion, "Daily goal verified.")
        is VerificationResult.AlreadyVerified -> successFeedback(currentCompletion, "Today’s solution is already verified.")
        VerificationResult.NoQualifyingSubmission -> VerificationFeedback(
            "No accepted solutions found for today.",
            Warning,
            Symbol.Alert,
        )
        is VerificationResult.Failed -> VerificationFeedback(result.error.message, ErrorRed, Symbol.Alert)
        VerificationResult.UsernameChanged -> VerificationFeedback(
            "Your username changed during verification. Try again with the current username.",
            Warning,
            Symbol.Alert,
        )
        null -> null
    }

private fun successFeedback(currentCompletion: Boolean, message: String): VerificationFeedback? =
    VerificationFeedback(message, Mint, Symbol.Check).takeIf { currentCompletion }

internal fun dayCount(days: Int): String = "$days ${if (days == 1) "day" else "days"}"
