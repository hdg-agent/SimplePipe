package com.hdg.simplepipe.navigation

import androidx.navigation3.runtime.NavKey

/** The first destination; Back from any other top-level destination returns here. */
val StartRoute: NavKey = TopLevelDestination.Feed.route

/**
 * Shows [destination] as the current top-level destination.
 *
 * The back stack becomes `[Start]` for the start destination and `[Start, destination]`
 * otherwise, so that Back always leads to the start destination before leaving the app.
 * The start entry is kept in place to preserve its state.
 */
fun MutableList<NavKey>.selectTopLevel(destination: TopLevelDestination) {
    if (firstOrNull() != StartRoute) {
        add(0, StartRoute)
    }
    while (size > 1) {
        removeAt(lastIndex)
    }
    if (destination.route != StartRoute) {
        add(destination.route)
    }
}

/** The top-level destination that owns the current screen, or `null` if none does. */
fun List<NavKey>.currentTopLevel(): TopLevelDestination? {
    val route = lastOrNull { key -> TopLevelDestination.entries.any { it.route == key } }
    return TopLevelDestination.entries.firstOrNull { it.route == route }
}
