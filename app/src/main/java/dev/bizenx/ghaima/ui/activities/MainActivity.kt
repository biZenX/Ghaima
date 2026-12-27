package dev.bizenx.ghaima.ui.activities

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import kotlinx.coroutines.launch
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.ui.components.dialogs.AppUpdateSheet
import dev.bizenx.ghaima.ui.features.globe.SceneGlobeScreen
import dev.bizenx.ghaima.ui.features.onboarding.OnboardingScreen
import dev.bizenx.ghaima.ui.features.weather.SettingsPageScreen
import dev.bizenx.ghaima.ui.features.weather.WeatherScreen
import dev.bizenx.ghaima.ui.navigation.AppNavDisplay
import dev.bizenx.ghaima.ui.navigation.AppNavTransitions
import dev.bizenx.ghaima.ui.navigation.LocalPaneNavigation
import dev.bizenx.ghaima.ui.navigation.GhaimaNavigationViewModel
import dev.bizenx.ghaima.ui.navigation.GhaimaRoute
import dev.bizenx.ghaima.ui.navigation.PaneNavigation
import dev.bizenx.ghaima.ui.navigation.ROUTE_METADATA_KEY
import dev.bizenx.ghaima.ui.navigation.TwoPaneScene
import dev.bizenx.ghaima.ui.navigation.TwoPaneSceneStrategy
import dev.bizenx.ghaima.ui.navigation.UnderlayBlur
import dev.bizenx.ghaima.ui.navigation.rememberPaneLayout
import dev.bizenx.ghaima.ui.theme.GhaimaTheme
import dev.bizenx.ghaima.ui.theme.LocalizedContent
import dev.bizenx.ghaima.update.AppUpdater
import dev.bizenx.ghaima.update.UpdateState
import dev.bizenx.ghaima.weather.WeatherRepository
import dev.bizenx.ghaima.weather.notify.WeatherNotifications
import dev.bizenx.ghaima.weather.widget.EXTRA_WIDGET_LOCATION
import dev.bizenx.ghaima.weather.widget.WeatherWidgetUpdater

class MainActivity : ComponentActivity() {
    private val navViewModel: GhaimaNavigationViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openTarget(intent)
    }

    private fun openTarget(intent: Intent) {
        // Reopening from recents delivers the old widget or notification tap again.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val alert = intent.getStringExtra(WeatherNotifications.EXTRA_ALERT)
        val location = intent.getStringExtra(EXTRA_WIDGET_LOCATION)
        if (alert == null && location == null) return
        if (navViewModel.backStack.firstOrNull() != GhaimaRoute.Weather) return
        navViewModel.navigate(GhaimaRoute.Weather)
        alert?.let { navViewModel.alertToOpen = it }
        location?.let { WeatherWidgetUpdater.openInApp(this, it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        val startedAt = SystemClock.uptimeMillis()
        // Hold the splash until the cached weather is ready so the UI doesn't pop from empty to full, with a cap so it can't hang.
        val settings = SettingsRepository(this)
        val onboarding = !settings.isOnboardingCompleted()
        splash.setKeepOnScreenCondition { !onboarding && !WeatherRepository.isLoaded && SystemClock.uptimeMillis() - startedAt < SPLASH_MAX_MS }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        navViewModel.ensureInitialized(onboarding)
        AppUpdater.cleanupOldApks(this)
        if (savedInstanceState == null) openTarget(intent)

        setContent {
            val updateState by AppUpdater.state.collectAsState()
            var showUpdatePrompt by rememberSaveable { mutableStateOf(false) }
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        lifecycleScope.launch {
                            val result = AppUpdater.checkForUpdate(this@MainActivity, manual = false)
                            if (result is UpdateState.Available || result is UpdateState.ReadyToInstall) {
                                showUpdatePrompt = true
                            }
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LocalizedContent {
            val backStack = navViewModel.backStack
            val paneLayout = rememberPaneLayout()
            navViewModel.isTwoPane = paneLayout != null
            val paneStrategy = remember(paneLayout) { TwoPaneSceneStrategy(paneLayout) }
            val paneNavigation = remember(navViewModel) {
                PaneNavigation(
                    pop = { navViewModel.pop() },
                    lastNavWasPop = { navViewModel.lastNavWasPop },
                )
            }

            CompositionLocalProvider(
                LocalPaneNavigation provides paneNavigation,
            ) {
                AppNavTransitions.TrackPredictiveBackRelease()
                AppNavDisplay(
                    backStack = backStack,
                    modifier = Modifier.fillMaxSize(),
                    onBack = { navViewModel.pop() },
                    sceneStrategies = listOf(paneStrategy),
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                        remember { AppNavTransitions.predictiveBackDecorator<GhaimaRoute>() },
                    ),
                    transitionSpec = {
                        if (initialState is TwoPaneScene || targetState is TwoPaneScene) AppNavTransitions.paneFade() else AppNavTransitions.push()
                    },
                    popTransitionSpec = {
                        if (initialState is TwoPaneScene || targetState is TwoPaneScene) AppNavTransitions.paneFade() else AppNavTransitions.pop()
                    },
                    predictivePopTransitionSpec = { swipeEdge ->
                        if (initialState is TwoPaneScene || targetState is TwoPaneScene) AppNavTransitions.paneFade() else AppNavTransitions.predictivePop(swipeEdge)
                    },
                    entryProvider = entryProvider<GhaimaRoute> {
                        entry<GhaimaRoute.Onboarding>(metadata = mapOf(ROUTE_METADATA_KEY to GhaimaRoute.Onboarding)) {
                            GhaimaTheme {
                                OnboardingScreen(
                                    onFinished = {
                                        settings.setOnboardingCompleted(true)
                                        navViewModel.finishOnboarding()
                                    },
                                )
                            }
                        }
                        entry<GhaimaRoute.Weather>(metadata = mapOf(ROUTE_METADATA_KEY to GhaimaRoute.Weather)) {
                            UnderlayBlur(
                                route = GhaimaRoute.Weather,
                                backStack = backStack,
                                lastNavWasPop = navViewModel.lastNavWasPop,
                            ) {
                                CompositionLocalProvider(LocalViewModelStoreOwner provides this@MainActivity) {
                                    WeatherScreen(
                                        onOpenSettings = { navViewModel.navigate(GhaimaRoute.Settings) },
                                        openAlert = navViewModel.alertToOpen,
                                        onAlertOpened = { navViewModel.alertToOpen = null },
                                    )
                                }
                            }
                        }
                        entry<GhaimaRoute.Settings>(metadata = mapOf(ROUTE_METADATA_KEY to GhaimaRoute.Settings)) {
                            UnderlayBlur(
                                route = GhaimaRoute.Settings,
                                backStack = backStack,
                                lastNavWasPop = navViewModel.lastNavWasPop,
                            ) {
                                SettingsScreen(
                                    onBack = { navViewModel.pop() },
                                    onOpenPage = { navViewModel.push(GhaimaRoute.SettingsDetail(it)) },
                                    onOpenSceneGlobe = { navViewModel.push(GhaimaRoute.SceneGlobe) },
                                )
                            }
                        }
                        entry<GhaimaRoute.SettingsDetail>(metadata = { mapOf(ROUTE_METADATA_KEY to it) }) { route ->
                            UnderlayBlur(
                                route = route,
                                backStack = backStack,
                                lastNavWasPop = navViewModel.lastNavWasPop,
                            ) {
                                SettingsPageScreen(
                                    page = route.page,
                                    onBack = { navViewModel.pop() },
                                )
                            }
                        }
                        entry<GhaimaRoute.SceneGlobe>(metadata = mapOf(ROUTE_METADATA_KEY to GhaimaRoute.SceneGlobe)) {
                            UnderlayBlur(
                                route = GhaimaRoute.SceneGlobe,
                                backStack = backStack,
                                lastNavWasPop = navViewModel.lastNavWasPop,
                            ) {
                                SceneGlobeScreen(onBack = { navViewModel.pop() })
                            }
                        }
                    },
                )
            }

            val showSheet = showUpdatePrompt && (
                updateState is UpdateState.Available ||
                    updateState is UpdateState.Downloading ||
                    updateState is UpdateState.ReadyToInstall ||
                    (updateState is UpdateState.Error && (updateState as UpdateState.Error).release != null)
                )
            if (showSheet) {
                GhaimaTheme {
                    AppUpdateSheet(
                        state = updateState,
                        autoPrompted = true,
                        onDismiss = { showUpdatePrompt = false },
                    )
                }
            }
            }
        }
    }
}

private const val SPLASH_MAX_MS = 1200L
