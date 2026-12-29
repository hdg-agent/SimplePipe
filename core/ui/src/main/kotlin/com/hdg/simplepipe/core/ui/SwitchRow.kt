package com.hdg.simplepipe.core.ui

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/**
 * A setting that is on or off. The whole row toggles the switch, and is announced as one switch
 * by accessibility services.
 */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    colors: ListItemColors = ListItemDefaults.colors(),
) {
    ListItem(
        modifier =
            modifier.toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        headlineContent = { Text(title) },
        supportingContent =
            if (summary != null) {
                { Text(summary) }
            } else {
                null
            },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        colors = colors,
    )
}
