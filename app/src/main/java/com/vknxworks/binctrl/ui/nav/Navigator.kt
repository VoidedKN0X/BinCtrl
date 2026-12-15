package com.vknxworks.binctrl.ui.nav

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import com.vknxworks.binctrl.data.model.Point
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/** One place that knows where things open. */
class Navigator(val nav: NavHostController) {
    /** Shows a main tab (set by the scaffold). */
    var selectTab: (Any) -> Unit = {}

    fun navigate(route: Any) = nav.navigate(route) { launchSingleTop = true }

    /**
     * Back from a pushed screen. Ignored while a navigation is still running (a second tap, or Space on a still-focused
     * back button, arrives while the previous screen animates out) and on the root screen: popping the root left an
     * empty NavHost (a blank screen).
     */
    fun back() {
        if (shouldPop(nav.previousBackStackEntry != null, nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED)) nav.popBackStack()
    }

    companion object {
        /** Whether Back may pop: there is a screen under this one, and this one has finished arriving. */
        fun shouldPop(hasPrevious: Boolean, currentResumed: Boolean): Boolean = hasPrevious && currentResumed
    }

    /** Closes every pushed screen and shows [tab]. */
    fun home(tab: Any = UpcomingRoute) {
        nav.popBackStack(nav.graph.findStartDestination().id, inclusive = false)
        selectTab(tab)
    }
}

/** What screens hand each other that doesn't fit in a route. */
object UiState {
    /** The calendar shows this day (its month, selected) next time it's on screen. */
    val showDay = MutableStateFlow<LocalDate?>(null)
    /** The collection point picked in the list of other collection points. */
    var pickedPoint: Point? = null
    /** "Add your address" was opened by itself already in this run. */
    var askedFirstAddress = false
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
