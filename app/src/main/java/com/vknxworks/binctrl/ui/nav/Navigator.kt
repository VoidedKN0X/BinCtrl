package com.vknxworks.binctrl.ui.nav

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.vknxworks.binctrl.data.model.Point
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/** One place that knows where things open. */
class Navigator(val nav: NavHostController) {
    /** Shows a main tab (set by the scaffold). */
    var selectTab: (Any) -> Unit = {}

    fun navigate(route: Any) = nav.navigate(route) { launchSingleTop = true }

    fun back() {
        nav.popBackStack()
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
