package com.hdg.simplepipe.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TopLevelNavigationTest {
    @Test
    fun `selecting the start destination leaves only the start route`() {
        val backStack = mutableListOf<NavKey>(FeedRoute, LibraryRoute, SettingsRoute)

        backStack.selectTopLevel(TopLevelDestination.Feed)

        assertEquals(listOf<NavKey>(FeedRoute), backStack)
    }

    @Test
    fun `selecting another destination keeps the start route below it`() {
        val backStack = mutableListOf<NavKey>(FeedRoute)

        backStack.selectTopLevel(TopLevelDestination.Subscriptions)

        assertEquals(listOf(FeedRoute, SubscriptionsRoute), backStack)
    }

    @Test
    fun `switching between non-start destinations replaces the previous one`() {
        val backStack = mutableListOf<NavKey>(FeedRoute, SubscriptionsRoute, SettingsRoute)

        backStack.selectTopLevel(TopLevelDestination.Library)

        assertEquals(listOf(FeedRoute, LibraryRoute), backStack)
    }

    @Test
    fun `a back stack without the start route gets it back`() {
        val backStack = mutableListOf<NavKey>(LibraryRoute)

        backStack.selectTopLevel(TopLevelDestination.Subscriptions)

        assertEquals(listOf(FeedRoute, SubscriptionsRoute), backStack)
    }

    @Test
    fun `current top level is the nearest top-level route below the top`() {
        assertEquals(
            TopLevelDestination.Library,
            listOf(FeedRoute, LibraryRoute, SettingsRoute).currentTopLevel(),
        )
        assertEquals(TopLevelDestination.Feed, listOf<NavKey>(FeedRoute).currentTopLevel())
        assertNull(listOf<NavKey>(SettingsRoute).currentTopLevel())
    }
}
