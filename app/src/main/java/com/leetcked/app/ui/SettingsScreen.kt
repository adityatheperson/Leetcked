package com.leetcked.app.ui

import android.os.SystemClock
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.leetcked.app.service.YOUTUBE
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.leetcked.app.domain.RestrictionState
import kotlinx.coroutines.delay
import java.time.Instant

@Composable
internal fun SettingsScreen(
    state: RestrictionState,
    now: Instant,
    version: String,
    onChangeUsername: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onAllowance: (Int) -> Unit,
    onManageApps: () -> Unit,
    onAccessibilitySettings: () -> Unit,
    onEmergency: () -> Unit,
    onClearData: () -> Unit,
    onDebug: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var limit by rememberSaveable { mutableStateOf<String?>(null) }
    limit?.let { input ->
        val minutes = input.toIntOrNull()?.takeIf { it in 0..1440 }
        AlertDialog(
            onDismissRequest = { limit = null },
            title = { Text("Daily time limit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Share these minutes across selected apps before blocking. Resets at midnight. Verify a solution to remove the limit for today.")
                    androidx.compose.material3.OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) limit = it },
                        label = { Text("Minutes per day") },
                        supportingText = { Text("0 blocks immediately · Maximum 1,440") },
                        singleLine = true,
                        isError = minutes == null && input.isNotEmpty(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = minutes != null, onClick = {
                    minutes?.let(onAllowance)
                    limit = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { limit = null }) { Text("Cancel") } },
        )
    }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val bypass = state.activeBypass?.takeIf { it.expiresAt > now }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeading("Settings")
        PanelBox {
            Column {
                SettingRow(
                    "LeetCode username",
                    state.settings.username?.let { "@$it · Change username" } ?: "Connect a username",
                    Symbol.User,
                    onClick = onChangeUsername,
                )
                HorizontalDivider(color = Divider)
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = state.settings.enabled,
                        role = Role.Switch,
                        onValueChange = onEnabledChange,
                    ).padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(Symbol.Lock, Modifier.size(20.dp), Secondary)
                    Column(Modifier.weight(1f)) {
                        Text("App restrictions", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (state.settings.enabled) "Enabled" else "Off",
                            style = MaterialTheme.typography.bodySmall,
                            color = Secondary,
                        )
                    }
                    Switch(checked = state.settings.enabled, onCheckedChange = null)
                }
                HorizontalDivider(color = Divider)
                SettingRow(
                    "Daily time limit",
                    if (state.settings.allowanceMinutes == 0) "Block immediately"
                    else "${state.settings.allowanceMinutes} min shared across selected apps",
                    Symbol.Clock,
                    onClick = { limit = state.settings.allowanceMinutes.takeIf { it > 0 }?.toString() ?: "" },
                )
                HorizontalDivider(color = Divider)
                SettingRow(
                    "Manage restricted apps",
                    "${state.selectedPackages.size} selected",
                    Symbol.Apps,
                    onClick = onManageApps,
                )
                HorizontalDivider(color = Divider)
                if (YOUTUBE in state.selectedPackages) {
                    val context = LocalContext.current
                    SettingRow(
                        "YouTube picture-in-picture",
                        "Turn off floating video in Android settings. This also applies on unlocked days.",
                        Symbol.Shield,
                        onClick = {
                            val page = Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS", Uri.parse("package:$YOUTUBE"))
                            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, page.data)
                            if (listOf(page, fallback).none { runCatching { context.startActivity(it) }.isSuccess }) {
                                Toast.makeText(context, "Open Android Settings → Apps → YouTube", Toast.LENGTH_LONG).show()
                            }
                        },
                    )
                    HorizontalDivider(color = Divider)
                }
                SettingRow(
                    "Accessibility settings",
                    when {
                        !state.accessibilityEnabled -> "Service off"
                        !state.serviceConnected -> "Enabled · waiting for service connection"
                        else -> "Service connected"
                    },
                    Symbol.Shield,
                    onClick = onAccessibilitySettings,
                )
            }
        }
        PanelBox {
            SettingRow(
                "Emergency Access",
                when {
                    bypass != null -> "Active · ${countdown(now, bypass.expiresAt, seconds = true)} remaining"
                    state.bypassUsedToday -> "Used today · available again tomorrow"
                    !state.settings.enabled -> "Available when restrictions are enabled"
                    state.completion != null -> "Daily goal already verified"
                    state.selectedPackages.isEmpty() -> "Select an app to use emergency access"
                    else -> "5 minutes available today"
                },
                Symbol.Clock,
                onClick = onEmergency.takeIf { state.locked && !state.bypassUsedToday && state.selectedPackages.isNotEmpty() },
            )
        }
        PanelBox {
            Column {
                SettingRow("Privacy", "What Leetcked observes and stores", Symbol.Shield, onClick = { showPrivacy = true })
                HorizontalDivider(color = Divider)
                SettingRow("About Leetcked", "Version $version", Symbol.Code, onClick = { showAbout = true })
                HorizontalDivider(color = Divider)
                SettingRow("Clear local data", "Erase settings, app selections and history", Symbol.Refresh, ErrorRed) {
                    showClearDialog = true
                }
                if (onDebug != null) {
                    HorizontalDivider(color = Divider)
                    SettingRow("Development tools", "Simulate verification and expiration", Symbol.Code, Orange, onDebug)
                }
            }
        }
    }
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear local data?") },
            text = { Text("This permanently removes your saved username, app selections, verified days and emergency access history from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearData()
                    },
                ) { Text("Clear data", color = ErrorRed) }
            },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Cancel") } },
        )
    }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text("Privacy") },
            text = {
                Text(
                    "Your settings, app list and verified history stay on this device. When you request a LeetCode check, Leetcked uses your public username. Android grants window access for PiP detection. Leetcked uses package names, window IDs, focus and bounds. It does not read screen content or keyboard input.",
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("Done") } },
        )
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("About Leetcked") },
            text = { Text("Leetcked $version\n\nSolve before you scroll. A personal accountability tool for building a daily LeetCode habit.") },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Done") } },
        )
    }
}

@Composable
private fun SettingRow(title: String, detail: String, symbol: Symbol, tint: Color = WarmWhite, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 63.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(symbol, Modifier.size(20.dp), if (tint == WarmWhite) Secondary else tint)
        Column(Modifier.weight(1f)) {
            Text(title, color = tint, style = MaterialTheme.typography.titleSmall)
            Text(detail, color = Secondary, style = MaterialTheme.typography.bodySmall)
        }
        if (onClick != null) Glyph(Symbol.ArrowRight, Modifier.size(16.dp), Secondary)
    }
}

@Composable
internal fun EmergencyDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val confirmedAt = rememberSaveable { SystemClock.elapsedRealtime() + 5_000L }
    var seconds by rememberSaveable { mutableIntStateOf(5) }
    LaunchedEffect(confirmedAt) {
        while (seconds > 0) {
            val remaining = (confirmedAt - SystemClock.elapsedRealtime()).coerceIn(0, 5_000L)
            seconds = ((remaining + 999L) / 1000L).toInt()
            if (seconds > 0) delay(remaining % 1000L + 1L)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Glyph(Symbol.Clock, tint = Warning) },
        title = { Text("Use emergency access?") },
        text = {
            Text(
                "Your selected apps will open for up to five minutes. Emergency access is available once per local day and does not count toward your streak.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = seconds == 0) {
                Text(if (seconds > 0) "Wait ${seconds}s" else "Start 5-minute access")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
