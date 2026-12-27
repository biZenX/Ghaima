package dev.bizenx.ghaima.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import dev.bizenx.ghaima.ui.features.weather.SettingsPage

sealed interface GhaimaRoute {
    data object Onboarding : GhaimaRoute
    data object Weather : GhaimaRoute
    data object Settings : GhaimaRoute
    data class SettingsDetail(val page: SettingsPage) : GhaimaRoute
    data object SceneGlobe : GhaimaRoute
}

class GhaimaNavigationViewModel : ViewModel() {
    val backStack = mutableStateListOf<GhaimaRoute>()
    var lastNavWasPop by mutableStateOf(false)
    var isTwoPane = false
    var alertToOpen by mutableStateOf<String?>(null)

    fun ensureInitialized(onboarding: Boolean) {
        if (backStack.isEmpty()) {
            backStack.add(if (onboarding) GhaimaRoute.Onboarding else GhaimaRoute.Weather)
        }
    }

    fun finishOnboarding() {
        lastNavWasPop = false
        backStack.clear()
        backStack.add(GhaimaRoute.Weather)
    }

    fun navigate(route: GhaimaRoute) {
        if (route is GhaimaRoute.Weather) {
            if (backStack.size > 1) lastNavWasPop = true
            while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
            if (backStack.isEmpty() || backStack.first() !is GhaimaRoute.Weather) {
                backStack.clear()
                backStack.add(GhaimaRoute.Weather)
            }
            return
        }
        if (isTwoPane) {
            while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        }
        if (backStack.lastOrNull() != route) {
            lastNavWasPop = false
            backStack.add(route)
        }
    }

    // Stacks on top of the open detail pane, where navigate() would replace it.
    fun push(route: GhaimaRoute) {
        if (backStack.lastOrNull() == route) return
        lastNavWasPop = false
        backStack.add(route)
    }

    fun pop() {
        if (backStack.size > 1) {
            lastNavWasPop = true
            backStack.removeAt(backStack.lastIndex)
        }
    }
}
