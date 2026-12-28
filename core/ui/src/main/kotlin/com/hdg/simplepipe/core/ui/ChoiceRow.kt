package com.hdg.simplepipe.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** The minimum height of a Material 3 menu item. */
private val MENU_ITEM_HEIGHT = 48.dp

/**
 * A setting with several values: the row shows the current one and opens a drop-down list of
 * [options] under itself, scrolled to the [selected] one.
 */
@Composable
fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    colors: ListItemColors = ListItemDefaults.colors(),
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        ListItem(
            modifier = Modifier.clickable(role = Role.DropdownList) { expanded = true },
            headlineContent = { Text(title) },
            supportingContent = { Text(label(selected)) },
            trailingContent = {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_drop_down),
                    contentDescription = null,
                    modifier = Modifier.rotate(if (expanded) 180f else 0f),
                )
            },
            colors = colors,
        )
        val scroll = rememberScrollState()
        val itemHeight = with(LocalDensity.current) { MENU_ITEM_HEIGHT.roundToPx() }
        // Measured, since a long label or a large font makes an item taller than the others.
        var selectedTop by remember { mutableIntStateOf(0) }
        LaunchedEffect(expanded, selectedTop) {
            // One item of context stays visible above the selected one.
            if (expanded) scroll.scrollTo((selectedTop - itemHeight).coerceAtLeast(0))
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(x = 16.dp, y = 0.dp),
            scrollState = scroll,
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    modifier =
                        Modifier
                            .onPlaced {
                                if (option == selected) selectedTop = it.positionInParent().y.roundToInt()
                            }.semantics {
                                role = Role.RadioButton
                                this.selected = option == selected
                            },
                    leadingIcon = { RadioButton(selected = option == selected, onClick = null) },
                )
            }
        }
    }
}
