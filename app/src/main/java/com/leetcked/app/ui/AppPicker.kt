package com.leetcked.app.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.FilterChip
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
    onToggle: (String, Boolean) -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onContinue: (() -> Unit)? = null,
) {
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
        verticalArrangement = Arrangement.spacedBy(13.dp),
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
        if (!typing) Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !onlySelected,
                onClick = { onlySelected = false },
                label = { Text("All apps") },
            )
            FilterChip(
                selected = onlySelected,
                onClick = { onlySelected = true },
                label = { Text("Selected ($selectedCount)") },
            )
        }
        if (!typing) Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onSelectAll, enabled = apps.isNotEmpty() && selectedCount < apps.size) {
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
                            onValueChange = { onToggle(app.packageName, it) },
                        )
                        .padding(horizontal = 3.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppGlyph(app.icon)
                    Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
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
