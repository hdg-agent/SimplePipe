package com.hdg.simplepipe.core.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Actions that the visible screen adds to the app's top bar, which belongs to the app shell.
 * The screen that registered last wins; a screen removes its actions when it leaves.
 */
@Stable
class TopBarActionsHolder {
    var actions: (@Composable RowScope.() -> Unit)? by mutableStateOf(null)
        private set
    private var owner: Any? = null

    internal fun set(
        owner: Any,
        actions: @Composable RowScope.() -> Unit,
    ) {
        this.owner = owner
        this.actions = actions
    }

    internal fun clear(owner: Any) {
        if (this.owner === owner) {
            this.owner = null
            actions = null
        }
    }
}

/** The app's [TopBarActionsHolder]; screens shown without the app shell get a detached one. */
val LocalTopBarActions = staticCompositionLocalOf { TopBarActionsHolder() }

/** Shows [content] in the app's top bar while the calling screen is composed. */
@Composable
fun TopBarActions(content: @Composable RowScope.() -> Unit) {
    val holder = LocalTopBarActions.current
    val owner = remember { Any() }
    val currentContent by rememberUpdatedState(content)
    DisposableEffect(holder, owner) {
        holder.set(owner) { currentContent() }
        onDispose { holder.clear(owner) }
    }
}
