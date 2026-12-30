package com.leetcked.app.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.leetcked.app.platform.InstalledApp

@Composable
internal fun AppPicker(
    apps: List<InstalledApp>,
    selected: Set<String>,
    state: com.leetcked.app.domain.RestrictionState,
    onToggle: (String, Boolean, Int) -> Unit,
    onSelectAll: (Int) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onContinue: (() -> Unit)? = null,
) {
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    target?.let { pkg ->
        val app = apps.find { it.packageName == pkg }
        val initial = (state.settings.limits[pkg]?.minutes ?: if (pkg in selected) state.settings.allowanceMinutes else 0).coerceIn(0, 1439)
        var hours by rememberSaveable(pkg) { mutableStateOf(initial / 60) }
        var minutes by rememberSaveable(pkg) { mutableStateOf(initial % 60) }
        val total = hours * 60 + minutes
        AlertDialog(
            onDismissRequest = { target = null },
            containerColor = Panel,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Daily time limit", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (pkg.isEmpty()) "How much time should each new app get?"
                        else "How much time should ${app?.label ?: pkg} get each day?")
                    Text("${hours}h ${minutes}m", style = MaterialTheme.typography.headlineMedium, color = Orange)
                    DurationSlider("Hours", hours, 23) { hours = it }
                    DurationSlider("Minutes", minutes, 59) { minutes = it }
                    Text(if (total == 0) "Block immediately until you solve."
                        else "Resets at midnight. Solve to unlock for the day.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pkg.isEmpty()) onSelectAll(total) else onToggle(pkg, true, total)
                    target = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { target = null }) { Text("Cancel") } },
        )
    }
    val typing = keyboardVisible()
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var onlySelected by rememberSaveable { mutableStateOf(false) }
    val shown = apps.filter { app ->
        (!onlySelected || app.packageName in selected) &&
            (app.label.contains(query.trim(), ignoreCase = true) ||
                app.packageName.contains(query.trim(), ignoreCase = true))
    }
    val selectedCount = apps.count { it.packageName in selected }
    Column(
        modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!typing) ScreenHeading(
            if (onContinue == null) "Apps" else "Choose apps",
            if (onContinue == null) "Choose what stays locked until you solve." else "Pick the apps you want to keep behind your daily goal.",
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
            label = { Text("Search installed apps") },
            leadingIcon = { Glyph(Symbol.Search, Modifier.size(19.dp), Secondary) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = "" }) {
                        Glyph(Symbol.Close, Modifier.size(19.dp), Secondary, "Clear search")
                    }
                }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            shape = ControlShape,
        )
        if (!typing) AppFilter(onlySelected, selectedCount) { onlySelected = it }
        if (!typing) Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { target = "" }, enabled = apps.isNotEmpty() && selectedCount < apps.size) {
                Text("Select all")
            }
            TextButton(onClick = onClear, enabled = selected.isNotEmpty()) {
                Text("Clear selection")
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty()) {
                item {
                    val title = when {
                        query.isNotBlank() -> "No matching apps"
                        onlySelected -> "No apps selected"
                        else -> "No eligible apps found"
                    }
                    val detail = when {
                        query.isNotBlank() -> "Try another search."
                        onlySelected -> "Switch to All apps to choose what to restrict."
                        else -> "Launchable apps appear here when they can be restricted."
                    }
                    EmptyState(title, detail, Symbol.Apps)
                }
            }
            items(shown, key = { it.packageName }) { app ->
                val checked = app.packageName in selected
                Row(
                    Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .toggleable(
                            value = checked,
                            role = Role.Switch,
                            onValueChange = { if (it) target = app.packageName else onToggle(app.packageName, false, 0) },
                        )
                        .padding(horizontal = 0.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppGlyph(app.icon)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.titleMedium)
                        if (checked) {
                            val limit = state.settings.limits[app.packageName]?.minutes
                            val left = (state.remainingFor(app.packageName) + 59999) / 60000
                            val label = when (limit) {
                                null -> "Shared limit"
                                0 -> "Block immediately"
                                else -> "${limit / 60}h ${limit % 60}m daily"
                            }
                            TextButton(onClick = { target = app.packageName }) {
                                Text(if (state.pending && limit != 0) "$label · ${left}m left" else label)
                            }
                        }
                    }
                    Switch(checked = checked, onCheckedChange = null)
                }
                HorizontalDivider(color = Divider)
            }
        }
        if (!typing && onContinue != null) {
            PrimaryAction("Continue", onContinue, icon = Symbol.ArrowRight)
            if (selectedCount == 0) {
                Text("You can add apps later in the Apps tab.", color = Secondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun DurationSlider(label: String, value: Int, max: Int, change: (Int) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { change(value - 1) },
                enabled = value > 0,
                modifier = Modifier.semantics { contentDescription = "Decrease $label" },
            ) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Slider(
                value = value.toFloat(),
                onValueChange = { change(it.roundToInt().coerceIn(0, max)) },
                valueRange = 0f..max.toFloat(),
                steps = max - 1,
                colors = SliderDefaults.colors(
                    activeTrackColor = Orange,
                    inactiveTrackColor = Divider,
                    activeTickColor = Orange,
                    inactiveTickColor = Divider,
                ),
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = label
                    stateDescription = "$value of $max"
                },
            )
            IconButton(
                onClick = { change(value + 1) },
                enabled = value < max,
                modifier = Modifier.semantics { contentDescription = "Increase $label" },
            ) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Composable
private fun AppFilter(selectedOnly: Boolean, count: Int, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup().background(Panel, ControlShape).padding(4.dp)) {
        listOf("All apps", "Selected ($count)").forEachIndexed { index, label ->
            val active = selectedOnly == (index == 1)
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (active) Elevated else Panel)
                    .selectable(active, role = Role.Tab) { onChange(index == 1) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.titleSmall, color = if (active) WarmWhite else Secondary)
            }
        }
    }
}
