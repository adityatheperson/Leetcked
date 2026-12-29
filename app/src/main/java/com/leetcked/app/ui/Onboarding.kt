package com.leetcked.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.leetcked.app.domain.LeetCodeErrorKind
import com.leetcked.app.domain.ProfileResult

@Composable
internal fun WelcomeScreen(onStart: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(17.dp),
    ) {
        Brand()
        PanelBox(Modifier.padding(top = 8.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LockDial(unlocked = false, welcome = true)
            }
        }
        Text(
            "Solve before\nyou scroll.",
            style = MaterialTheme.typography.displaySmall,
        )
        Text(
            "Unlock your distracting apps by solving one LeetCode problem each day.",
            style = MaterialTheme.typography.bodyLarge,
            color = Secondary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WelcomeRow(Symbol.User, "Connect your LeetCode profile")
            WelcomeRow(Symbol.Apps, "Choose which apps to restrict")
            WelcomeRow(Symbol.Code, "Solve one problem to unlock your day")
        }
        Spacer(Modifier.height(2.dp))
        PrimaryAction("Get Started", onStart, icon = Symbol.ArrowRight)
    }
}

@Composable
private fun WelcomeRow(symbol: Symbol, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            Modifier.size(32.dp).background(Surface, RoundedIcon),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(symbol, Modifier.size(17.dp), Orange)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private val RoundedIcon = androidx.compose.foundation.shape.RoundedCornerShape(9.dp)

@Composable
internal fun SetupHeader(step: Int, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Glyph(Symbol.ArrowLeft, description = "Back")
        }
        Text(
            "STEP $step OF 3",
            Modifier.weight(1f).padding(start = 7.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { index ->
                Box(Modifier.size(20.dp, 3.dp).background(if (index < step) Orange else Divider, RoundedIcon))
            }
        }
    }
}

@Composable
internal fun ConnectScreen(
    initialUsername: String?,
    changing: Boolean,
    validation: UsernameValidation,
    simulated: Boolean,
    onInput: () -> Unit,
    onValidate: (String) -> Unit,
    onConnect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var username by rememberSaveable(initialUsername) { mutableStateOf(initialUsername.orEmpty()) }
    val result = validation.result
    val successfulProfile = (result as? ProfileResult.Success)?.profile
    val error = (result as? ProfileResult.Failure)?.error
    val canConnectLocally = error != null &&
        error.kind != LeetCodeErrorKind.INVALID_USERNAME &&
        error.kind != LeetCodeErrorKind.INVALID_INPUT &&
        Regex("^[A-Za-z0-9_-]{1,50}$").matches(username.trim())
    val canValidate = username.isNotBlank() && !validation.loading && !validation.saving
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onValidate(username.trim())
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(17.dp),
    ) {
        ScreenHeading(
            if (changing) "Change username" else "Connect LeetCode",
            if (changing) {
                "A new username starts a separate history. Any unlock earned by your current username expires immediately."
            } else {
                "Use the public username you solve problems with on any device."
            },
        )
        if (simulated) {
            LineNotice("Development simulation is active. Profile and submission data can be simulated.", tint = Warning)
        }
        OutlinedTextField(
            value = username,
            onValueChange = {
                username = it
                onInput()
            },
            label = { Text("LeetCode username") },
            leadingIcon = { Glyph(Symbol.User, Modifier.size(19.dp), Secondary) },
            modifier = Modifier.fillMaxWidth(),
            shape = ControlShape,
            enabled = !validation.saving,
            isError = error != null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (canValidate) submit() }),
        )
        if (successfulProfile != null) {
            PanelBox {
                Column(
                    Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Badge(if (successfulProfile.simulated) "Simulated profile" else "Profile found", Mint, Symbol.Check)
                    Text("@${successfulProfile.username}", style = MaterialTheme.typography.titleMedium)
                    val stats = listOf(
                        "Solved" to successfulProfile.total,
                        "Easy" to successfulProfile.easy,
                        "Medium" to successfulProfile.medium,
                        "Hard" to successfulProfile.hard,
                    ).filter { it.second != null }
                    if (stats.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            stats.forEach { (label, count) ->
                                Stat(label, count.toString(), Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            PrimaryAction(
                if (changing) "Save username" else "Continue",
                { onConnect(successfulProfile.username) },
                loading = validation.saving,
                icon = Symbol.ArrowRight,
            )
        } else {
            error?.let { LineNotice(it.message, tint = ErrorRed) }
            PrimaryAction(
                text = when {
                    validation.loading -> "Checking profile…"
                    error != null -> "Retry"
                    else -> "Connect Account"
                },
                onClick = submit,
                enabled = canValidate,
                loading = validation.loading,
                icon = Symbol.ArrowRight,
            )
            if (canConnectLocally) {
                Text(
                    "You can save this username locally and try verification later. Saving it does not unlock any apps.",
                    color = Secondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                SecondaryAction(
                    if (validation.saving) "Saving username…" else "Continue without validation",
                    { onConnect(username.trim()) },
                    enabled = !validation.saving,
                )
            } else if (simulated) {
                TextButton(
                    enabled = !validation.loading && !validation.saving,
                    onClick = {
                        username = "leetcked-demo"
                        submit()
                    },
                    contentPadding = PaddingValues(horizontal = 5.dp),
                ) {
                    Text("Use demo username")
                }
            }
        }
        LineNotice(
            "No password is required. A public username does not establish ownership of the account.",
            icon = Symbol.Shield,
        )
    }
}

@Composable
internal fun PermissionScreen(
    permissionGranted: Boolean,
    hasSelectedApps: Boolean,
    saving: Boolean,
    onOpenSettings: () -> Unit,
    onFinish: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mayEnable = permissionGranted && hasSelectedApps
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeading(
            "Enable accessibility",
            "Android accessibility lets Leetcked show a blocking screen when a selected app opens.",
        )
        PanelBox {
            Column(
                Modifier.fillMaxWidth().padding(19.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Glyph(Symbol.Shield, Modifier.size(32.dp), if (permissionGranted) Mint else Orange)
                Badge(
                    if (permissionGranted) "Access enabled" else "Access off",
                    if (permissionGranted) Mint else Warning,
                )
                Text(
                    "Android grants window access. Leetcked uses app names, window IDs, focus and bounds to detect floating video. It does not read screen text, messages, passwords or keystrokes.",
                    color = Secondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        PrimaryAction(
            "Open Accessibility Settings",
            onOpenSettings,
            loading = false,
            icon = Symbol.External,
        )
        Text(
            "In Android Settings, find Leetcked under installed or downloaded apps and turn on its service. You can turn it off in the same place.",
            color = Secondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (!permissionGranted) {
            LineNotice(
                "If Android says “Restricted setting,” open Leetcked’s app info and look for “Allow restricted settings” in the menu. Availability varies by device.",
                icon = Symbol.Alert,
            )
        }
        if (mayEnable) {
            PrimaryAction(
                "Enable restrictions",
                { onFinish(true) },
                loading = saving,
                icon = Symbol.ArrowRight,
            )
        } else {
            SecondaryAction(
                if (saving) "Finishing setup…" else if (permissionGranted) "Continue" else "Continue without access",
                { onFinish(false) },
                enabled = !saving,
                icon = Symbol.ArrowRight,
            )
            Text(
                if (permissionGranted) "Select apps before turning on restrictions." else "App restrictions require accessibility access.",
                color = Secondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
internal fun LoadingScreen() {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Brand()
        Spacer(Modifier.height(23.dp))
        CircularProgressIndicator(Modifier.size(24.dp))
        Spacer(Modifier.height(9.dp))
        Text("Loading your setup…", color = Secondary, textAlign = TextAlign.Center)
    }
}
