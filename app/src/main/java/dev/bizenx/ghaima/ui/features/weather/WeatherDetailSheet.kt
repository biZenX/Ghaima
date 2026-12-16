package dev.bizenx.ghaima.ui.features.weather

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import android.content.Intent
import android.net.Uri
import java.util.Calendar
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.weather.location.PlaceNames
import dev.bizenx.ghaima.utils.latinDigits
import dev.bizenx.ghaima.weather.sky.AuroraForecast
import dev.bizenx.ghaima.weather.sky.SkyEvent
import dev.bizenx.ghaima.weather.sky.SkyEvents
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.mutableStateMapOf
import android.content.Context
import dev.bizenx.ghaima.weather.effects.WeatherEffectHaptics
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.layout.Layout
import dev.bizenx.ghaima.ui.modifiers.headerIsolation
import dev.bizenx.ghaima.ui.modifiers.progressiveBlur
import dev.bizenx.ghaima.ui.modifiers.BlurDirection
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.util.lerp
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import dev.bizenx.ghaima.ui.modifiers.heatHaze
import dev.bizenx.ghaima.ui.modifiers.rainOnGlass
import dev.bizenx.ghaima.weather.effects.RainSurface
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.foundation.layout.PaddingValues
import dev.bizenx.ghaima.ui.core.containers.RoundedCardContainer
import dev.bizenx.ghaima.ui.theme.Shapes
import dev.bizenx.ghaima.ui.theme.Typography
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import dev.bizenx.ghaima.ui.theme.Text
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.MutableFloatState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.activity.compose.BackHandler
import android.view.Window
import android.content.ContextWrapper
import android.app.Activity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.utils.TimedSection
import dev.bizenx.ghaima.utils.perfSection
import dev.bizenx.ghaima.utils.DeviceUtils
import dev.bizenx.ghaima.utils.CompatibilityMode
import dev.bizenx.ghaima.utils.HapticUtil
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.hourIsDay
import dev.bizenx.ghaima.weather.hourStripLabel
import dev.bizenx.ghaima.weather.WeatherRepository
import dev.bizenx.ghaima.weather.effects.DeviceWeatherHaptics
import dev.bizenx.ghaima.weather.location.DeviceLocationSource
import dev.bizenx.ghaima.weather.effects.WeatherEffectSpec
import dev.bizenx.ghaima.weather.effects.WeatherEffects
import dev.bizenx.ghaima.weather.effects.WeatherSimulation
import dev.bizenx.ghaima.weather.model.DailyForecast
import dev.bizenx.ghaima.ui.components.LocalWeatherIconStyle
import dev.bizenx.ghaima.ui.glass.LocalGlassState
import dev.bizenx.ghaima.ui.glass.glassCardSurface
import dev.bizenx.ghaima.ui.glass.rememberGlassState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.bizenx.ghaima.ui.components.WeatherDetailIcon
import dev.bizenx.ghaima.ui.components.WeatherIcon
import dev.bizenx.ghaima.weather.TemperatureUnit
import dev.bizenx.ghaima.weather.WeatherDetailSlot
import dev.bizenx.ghaima.weather.WeatherIconStyle
import dev.bizenx.ghaima.weather.WeatherUnits
import dev.bizenx.ghaima.weather.location.WeatherPlace
import androidx.compose.ui.res.pluralStringResource
import dev.bizenx.ghaima.weather.SolarTimes
import dev.bizenx.ghaima.weather.model.HourlyForecast
import dev.bizenx.ghaima.weather.model.WeatherAlert
import dev.bizenx.ghaima.weather.model.WeatherError
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import dev.bizenx.ghaima.weather.provider.WeatherProviders
import dev.bizenx.ghaima.weather.MoonPhase
import dev.bizenx.ghaima.weather.moonPhaseAt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import android.content.SharedPreferences
import androidx.compose.foundation.Canvas
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer
import java.util.concurrent.ConcurrentHashMap

internal class WeatherPresentation(
    val snapshot: WeatherSnapshot?,
    val palette: WeatherPalette,
    val effectSpec: WeatherEffectSpec,
    val units: WeatherUnits,
    val now: Long,
    val haptics: WeatherEffectHaptics?,
    val iconStyle: WeatherIconStyle,
    val timeline: WeatherTimeline? = null,
    val clock: () -> Long = { now },
    val clockLabel: Long = now,
    val timelineAtNow: Boolean = true,
)

@Composable
internal fun rememberWeatherPresentation(real: WeatherSnapshot?, timeline: WeatherTimeline? = null): WeatherPresentation {
    val context = LocalContext.current
    val settings = remember { SettingsRepository(context) }
    var settingsVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> settingsVersion++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val simulation = remember(settingsVersion) { settings.getSimulatedWeather() }
    val timeOverride = remember(settingsVersion) { settings.getSimulatedTimeOfDay() }
    val tempOverride = remember(settingsVersion) { settings.getSimulatedTempC() }
    val alertOverride = remember(settingsVersion) { settings.getSimulatedAlertId() }
    val simulated = real?.let { r -> simulation?.let { WeatherSimulation.apply(r, it) } ?: r }
    val baseSnapshot = simulated?.let { WeatherSimulation.withTimeOfDay(it, timeOverride) }?.let { s -> tempOverride?.let { s.copy(tempC = it) } ?: s }
        ?.let { s -> WeatherSimulation.alertsFor(alertOverride, System.currentTimeMillis())?.let { s.copy(alerts = it) } ?: s }
    val units = remember(settingsVersion) { WeatherUnits.from(settings) }
    val iconStyle = remember(settingsVersion) { WeatherIconStyle.fromId(settings.getWeatherIconStyle()) }
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            clock = System.currentTimeMillis()
        }
    }
    val now = WeatherSimulation.timeFor(baseSnapshot, timeOverride, clock)
    val timelineEnabled = remember(settingsVersion) { settings.isAmbientTimelineEnabled() }
    val looping = timeline?.loop == true
    val points = remember(baseSnapshot, now / 60_000L, looping) { baseSnapshot?.let { timelinePoints(it, now, looping) }.orEmpty() }
    val timelineActive = timeline != null && timelineEnabled && points.size > 1
    SideEffect { timeline?.points = if (timelineEnabled) points else emptyList() }
    val step by remember(timeline) { derivedStateOf { timeline?.value?.roundToInt() ?: 0 } }
    val atNow by remember(timeline) { derivedStateOf { (timeline?.value ?: 0f) < 0.001f } }
    val tempHalfDegrees by remember(timeline) { derivedStateOf { ((timeline?.tempAt(timeline.value) ?: 0.0) * 2).roundToInt() } }
    val virtualQuarterHour by remember(timeline) { derivedStateOf { (timeline?.timeAt(timeline.value) ?: 0L) / QUARTER_HOUR_MS } }
    val snapshot = if (!timelineActive || baseSnapshot == null || atNow) {
        baseSnapshot
    } else {
        val point = points[step.coerceIn(0, points.lastIndex)]
        baseSnapshot.copy(
            tempC = tempHalfDegrees / 2.0,
            condition = point.condition,
            conditionText = displayCondition(context, point.condition, point.conditionText),
            isDay = point.isDay,
            chanceOfRain = point.chanceOfRain ?: baseSnapshot.chanceOfRain,
        )
    }
    val paletteNow = if (timelineActive && !atNow) virtualQuarterHour * QUARTER_HOUR_MS else now
    val palette = animatedPalette(
        remember(snapshot?.condition, snapshot?.isDayAt(), snapshot?.extras?.sunriseMillis, snapshot?.extras?.sunsetMillis, paletteNow / 60_000L, timeOverride) {
            WeatherPalette.from(snapshot, paletteNow, timeOverride)
        },
    )
    val effects = remember(settingsVersion) { settings.isWeatherEffectsEnabled() && !DeviceUtils.isPowerSaveMode(context) }
    val haptics = remember(settingsVersion, effects) {
        DeviceWeatherHaptics(context).takeIf { effects && settings.isWeatherHapticsEnabled() }
    }
    val effectSpec = remember(effects, snapshot?.condition, snapshot?.isDayAt(), snapshot?.windKph, simulation?.id) {
        snapshot?.takeIf { effects }?.let { simulation?.spec ?: WeatherEffectSpec.from(it) } ?: WeatherEffectSpec.None
    }
    val activeTimeline = timeline?.takeIf { timelineActive }
    val clockProvider = remember(activeTimeline, now) { if (activeTimeline != null) ({ activeTimeline.timeAt(activeTimeline.value) }) else ({ now }) }
    val clockLabel = if (timelineActive && step > 0) points[step.coerceIn(0, points.lastIndex)].timeMillis else now
    return WeatherPresentation(snapshot, palette, effectSpec, units, now, haptics, iconStyle, activeTimeline, clockProvider, clockLabel, step == 0)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WeatherScreen(onOpenSettings: () -> Unit = {}) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val settings = remember { SettingsRepository(context) }
    val state by WeatherRepository.state.collectAsState()
    // Debug: every thirty frames, print what each named part of the page cost. Thirty, not more,
    // because this emulator renders about four frames a second, so a longer window outlives the run.
    LaunchedEffect(Unit) {
        if (dev.bizenx.ghaima.BuildConfig.DEBUG) {
            var frames = 0
            while (true) {
                withFrameNanos { }
                frames++
                if (frames % 15 == 0) dev.bizenx.ghaima.utils.PerfSections.dumpAndReset()
            }
        }
    }
    LaunchedEffect(state.snapshot) {
        if (state.snapshot != null) dev.bizenx.ghaima.utils.Perf.mark("weather-visible")
    }
    val timeline = remember { WeatherTimeline() }
    val presentation = rememberWeatherPresentation(state.snapshot, timeline)
    val snapshot = presentation.snapshot
    val units = presentation.units
    val now = presentation.now
    val palette = presentation.palette
    val effectSpec = presentation.effectSpec
    val effectHaptics = presentation.haptics
    val advice = rememberAiAdvice(state.snapshot, units)
    val visibleSections = rememberVisibleSections()
    fun selectPlace(place: WeatherPlace) {
        settings.setWeatherManualLocation(place.latitude, place.longitude, place.name)
        settings.setWeatherLocationMode("manual")
        scope.launch {
            WeatherRepository.clear(context)
            WeatherRepository.refresh(context, force = true)
        }
    }
    val sectionHeights = remember { mutableStateMapOf<MainSection, Int>() }
    val leftFixedBottom = remember { mutableIntStateOf(0) }
    val rightFixedBottom = remember { mutableIntStateOf(0) }
    val footerHeight = remember { mutableIntStateOf(0) }
    val placesHeight = remember { mutableIntStateOf(0) }

    val requestLocation = rememberLocationPermissionRequest { granted ->
        if (granted) scope.launch { WeatherRepository.refresh(context, force = true) }
    }
    var showLocations by remember { mutableStateOf(false) }
    val sheetTop = remember { mutableFloatStateOf(Float.NaN) }
    val sheetOpen = showLocations
    val screenWidthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val sheetCornerPx = with(LocalDensity.current) { 28.dp.toPx() }

    // Staged intro: content fades in first, the weather effects ease in afterwards, and the network refresh waits until it settles.
    val hasSnapshot = snapshot != null
    var effectsGo by remember { mutableStateOf(false) }
    LaunchedEffect(hasSnapshot) {
        if (hasSnapshot) {
            delay(EFFECTS_DELAY_MS)
            effectsGo = true
        }
    }
    val compatibility = CompatibilityMode.reducedMotion
    val contentAlpha by animateFloatAsState(if (hasSnapshot) 1f else 0f, if (compatibility) snap() else tween(CONTENT_FADE_MS), label = "contentAlpha")
    val effectRamp by animateFloatAsState(if (effectsGo) 1f else 0f, if (compatibility) snap() else tween(EFFECTS_FADE_MS, easing = LinearOutSlowInEasing), label = "effectRamp")

    LaunchedEffect(Unit) {
        WeatherRepository.ensureLoaded(context)
        if (WeatherRepository.state.value.snapshot != null) delay(REFRESH_DELAY_MS)
        val needsLocation = settings.getWeatherLocationMode() != "manual" && !DeviceLocationSource.hasPermission(context)
        if (needsLocation) {
            requestLocation()
        } else {
            val stale = WeatherRepository.isStale(context)
            val moved = !stale && WeatherRepository.hasMoved(context)
            if (stale || moved) WeatherRepository.refresh(context, force = moved)
        }
    }

    val rainSurfaces = remember { androidx.compose.runtime.mutableStateMapOf<String, RainSurfaceSource>() }
    // The card look the user picked, and the backdrop state its glass samples. The style rides on
    // the real card as a surface, so upstream's collapsing hero and its motion are untouched.
    val glassState = rememberGlassState(context)
    val glassHaze = rememberHazeState()
    val headerBottom = remember { mutableFloatStateOf(0f) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.Black,
            surface = palette.base,
            onSurface = palette.onBase,
            onSurfaceVariant = palette.onBaseMuted,
            background = palette.base,
            onBackground = palette.onBase,
        ),
        typography = Typography,
        shapes = Shapes,
    ) {
        val mapHost = remember { MapFullscreenHost() }
        var showShare by remember { mutableStateOf(false) }
        CompositionLocalProvider(LocalRainSurfaces provides rainSurfaces, LocalWeatherIconStyle provides presentation.iconStyle, LocalMapFullscreenHost provides mapHost, LocalGlassState provides glassState) {
        if (showLocations) {
            LocationPickerSheet(
                scope = scope,
                onDismissRequest = { showLocations = false },
                onTopChanged = { sheetTop.floatValue = it },
            )
        }
        val density = LocalDensity.current
        val collapse = remember { mutableFloatStateOf(0f) }
        val scrollTick = remember { mutableIntStateOf(0) }
        val ambient = remember { mutableFloatStateOf(0f) }
        // Reads the ambient fraction but only reports the change that matters, so the header does not
        // recompose on every frame while the view is expanding.
        val cardBorderShown by remember { derivedStateOf { ambient.floatValue == 0f } }
        val immersive = ambient.floatValue > 0.5f
        val rootHeightPx = remember { mutableIntStateOf(0) }
        val rootWidthPx = remember { mutableIntStateOf(0) }
        val ambientClockPx = remember { mutableIntStateOf(0) }
        val ambientForecastPx = remember { mutableIntStateOf(0) }
        val timelineActive = presentation.timeline != null
        val showTimelineReturn by remember { derivedStateOf { timeline.value > 0.05f } }
        LaunchedEffect(immersive) {
            if (!immersive) timeline.animateTo(scope, 0f)
        }
        LaunchedEffect(timeline) {
            snapshotFlow { timeline.value.roundToInt() }.drop(1).collect {
                if (ambient.floatValue > 0.5f) HapticUtil.performLightHaptic(view)
            }
        }
        BackHandler(enabled = immersive) { scope.launch { settleAmbient(ambient, 0f, compatibility) } }
        val window = remember(view) { view.context.findWindow() }
        DisposableEffect(immersive) {
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (immersive) controller?.hide(WindowInsetsCompat.Type.systemBars()) else controller?.show(WindowInsetsCompat.Type.systemBars())
            onDispose {}
        }
        DisposableEffect(Unit) {
            onDispose { window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars()) } }
        }
        Box(Modifier.fillMaxSize().onSizeChanged { rootHeightPx.intValue = it.height; rootWidthPx.intValue = it.width }.weatherGlass(effectSpec, snapshot, presentation.clock, { collapse.floatValue }, effectRamp, !sheetOpen && !mapHost.active)) {
                // The card's glass samples the sky, which is what it actually sits on. Marking the
                // scrolling content as the source instead broke the header's collapse: with a source
                // inside the scrollable the header stopped resizing as the page moved.
                Box(Modifier.matchParentSize().hazeSource(glassHaze)) {
                    TimedSection("sky") { WeatherSkyBackground(snapshot, presentation.clock, palette, collapse = { collapse.floatValue }) }
                }
                // The same sky, blurred, kept only under the cards: what a card shows through its
                // tint is the sky as it actually is at that spot, diffused by the glass.
                TimedSection("glass") {
                    GlassBackdrop(
                        snapshot = snapshot,
                        now = presentation.clock,
                        palette = palette,
                        collapse = { collapse.floatValue },
                        surfaces = rainSurfaces,
                    )
                }
                // The isolation band is the header's measured height plus a feather at every scroll
                // position. It used to blend towards the header height with the collapse fraction, so
                // during the transition the band was shorter than the header and cards showed through.
                val headerFeatherPx = with(density) { 40.dp.toPx() }
                // Upstream's own numbers, from WeatherDetailSheet.kt lines 413-420 of
                // sameerasw/Overcast at 19ae75a: the band is a 36 dp fade at rest and grows to the
                // header's measured bottom plus 40 dp only as the header collapses. Applying the
                // collapsed height at rest was the whole defect: it hung over the first card row,
                // over the moon and over the stars, and that is what he saw as washed art.
                val topFadePx = if (headerBottom.floatValue > 0f) {
                    val expandedFade = with(density) { 36.dp.toPx() }
                    val collapsedFade = headerBottom.floatValue + headerFeatherPx
                    expandedFade + (collapsedFade - expandedFade) * collapse.floatValue
                } else {
                    0f
                }
                val isolationRamp = headerIsolationRamp(collapse.floatValue)
                if (effectRamp > 0f) {
                    val effectsBottomFadePx = WindowInsets.navigationBars.getBottom(density) + with(density) { 20.dp.toPx() }
                    TimedSection("effects") {
                    WeatherEffects(
                        spec = effectSpec,
                        modifier = Modifier
                            .matchParentSize()
                            .progressiveBlur(blurRadius = 40f, height = topFadePx, direction = BlurDirection.TOP, showGradientOverlay = false)
                            .progressiveBlur(blurRadius = 14f, height = effectsBottomFadePx, direction = BlurDirection.BOTTOM, showGradientOverlay = false),
                        strength = 1.7f * effectRamp,
                        haptics = effectHaptics.takeIf { effectRamp > 0.6f },
                        surfaces = {
                            val all = rainSurfaces.entries.mapNotNull { (key, source) -> source.resolve(key) }
                            if (ambient.floatValue > 0.3f) return@WeatherEffects all.filter { it.key.startsWith(AMBIENT_SURFACE_PREFIX) }
                            val top = sheetTop.floatValue
                            val cards = all.filter { !it.key.startsWith(AMBIENT_SURFACE_PREFIX) && it.rect.top >= headerBottom.floatValue }
                            if (top.isNaN()) {
                                cards
                            } else {
                                cards.filter { it.rect.bottom <= top } +
                                    RainSurface("locations-sheet", Rect(0f, top, screenWidthPx, screenHeightPx), sheetCornerPx, 0f, screenWidthPx)
                            }
                        },
                        cover = {
                            val all = rainSurfaces.entries.mapNotNull { (key, source) -> source.resolve(key) }
                            if (ambient.floatValue > 0.3f) {
                                all.filter { it.key.startsWith(AMBIENT_SURFACE_PREFIX) }
                            } else {
                                all.filter { !it.key.startsWith(AMBIENT_SURFACE_PREFIX) }
                            }
                        },
                        scrollTick = { scrollTick.intValue },
                    )
                    }
                }
                val scrollState = rememberScrollState()
                val wide = LocalConfiguration.current.screenWidthDp >= TWO_PANE_MIN_WIDTH_DP
                val fold by rememberVerticalFold()
                val rootWidth = rootWidthPx.intValue
                val foldSplit = fold?.takeIf { rootWidth > 0 && it.left > 0 && it.right < rootWidth }
                val leftFraction = foldSplit?.let { it.left.toFloat() / rootWidth } ?: TWO_PANE_LEFT_WEIGHT
                val hingeFraction = foldSplit?.let { (it.right - it.left).toFloat() / rootWidth } ?: 0f
                val maxCollapsePx = with(density) { COLLAPSE_RANGE.toPx() }
                val ambientRangePx = with(density) { AMBIENT_RANGE_DP.dp.toPx() }
                val connection = remember(maxCollapsePx, ambientRangePx, compatibility, wide) {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (available.y != 0f) scrollTick.intValue++
                            if (ambient.floatValue > 0f && source == NestedScrollSource.UserInput) {
                                val next = (ambient.floatValue + available.y / ambientRangePx).coerceIn(0f, 1f)
                                val used = (next - ambient.floatValue) * ambientRangePx
                                ambient.floatValue = next
                                return Offset(0f, used)
                            }
                            if (wide || available.y >= 0f || collapse.floatValue >= 1f) return Offset.Zero
                            val next = (collapse.floatValue - available.y / maxCollapsePx).coerceIn(0f, 1f)
                            val consumed = -(next - collapse.floatValue) * maxCollapsePx
                            collapse.floatValue = next
                            return Offset(0f, consumed)
                        }

                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (available.y > 0f && collapse.floatValue <= 0f && source == NestedScrollSource.UserInput) {
                                val next = (ambient.floatValue + available.y / ambientRangePx).coerceIn(0f, 1f)
                                val used = (next - ambient.floatValue) * ambientRangePx
                                ambient.floatValue = next
                                return Offset(0f, used)
                            }
                            if (available.y <= 0f || collapse.floatValue <= 0f) return Offset.Zero
                            val next = (collapse.floatValue - available.y / maxCollapsePx).coerceIn(0f, 1f)
                            val used = -(next - collapse.floatValue) * maxCollapsePx
                            collapse.floatValue = next
                            return Offset(0f, used)
                        }

                        override suspend fun onPreFling(available: Velocity): Velocity {
                            val current = ambient.floatValue
                            if (current <= 0f || current >= 1f) return Velocity.Zero
                            val target = when {
                                available.y > AMBIENT_SETTLE_VELOCITY -> 1f
                                available.y < -AMBIENT_SETTLE_VELOCITY -> 0f
                                current > 0.5f -> 1f
                                else -> 0f
                            }
                            settleAmbient(ambient, target, compatibility)
                            if (target == 1f && current < 1f) HapticUtil.performConfirmHaptic(view)
                            return available
                        }
                    }
                }
                if (snapshot == null) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (state.loading || state.error == null) {
                            LoadingIndicator(Modifier.size(96.dp))
                        } else {
                            IconButton(
                                onClick = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    scope.launch { WeatherRepository.refresh(context, force = true) }
                                },
                                modifier = Modifier.size(96.dp),
                            ) {
                                Icon(painterResource(R.drawable.rounded_refresh_24), stringResource(R.string.weather_refresh), tint = palette.onBase, modifier = Modifier.size(40.dp))
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        // The screen said nothing before this: a refresh arrow and a place button with no
                        // sentence between them, so a dead network and a missing place looked identical.
                        Text(
                            errorLabel(context, state.error),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.onBase,
                            modifier = Modifier.padding(horizontal = 32.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(
                                when (state.error) {
                                    WeatherError.Network -> R.string.weather_empty_hint_network
                                    WeatherError.NoLocation, WeatherError.LocationPermission -> R.string.weather_empty_hint_location
                                    else -> R.string.weather_empty_hint_other
                                },
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onBase.copy(alpha = 0.72f),
                            modifier = Modifier.padding(horizontal = 32.dp),
                        )
                        Spacer(Modifier.height(24.dp))
                        FilledTonalButton(
                            onClick = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                showLocations = true
                            },
                        ) {
                            Icon(painterResource(R.drawable.rounded_location_on_24), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.weather_choose_location))
                        }
                        Spacer(Modifier.height(16.dp))
                        IconButton(
                            onClick = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                onOpenSettings()
                            },
                            modifier = Modifier.size(56.dp),
                        ) {
                            Icon(painterResource(R.drawable.rounded_settings_24), stringResource(R.string.weather_open_settings), tint = palette.onBase, modifier = Modifier.size(28.dp))
                        }
                    }
                } else {
                    var topPx by headerBottom
                    val bottomFadePx = WindowInsets.navigationBars.getBottom(density) + with(density) { 20.dp.toPx() }
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = contentAlpha }.nestedScroll(connection)) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        compositingStrategy = CompositingStrategy.Offscreen
                                        alpha = (1f - ambient.floatValue * 1.8f).coerceIn(0f, 1f)
                                    }
                                    .drawWithContent {
                                        drawContent()
                                        // The content fades out under the header and stays sharp
                                        // below it: the mask is what confines the frost to the
                                        // header's own band.
                                        if (topFadePx > 0f) {
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, Color.Black),
                                                    startY = 0f,
                                                    endY = topFadePx,
                                                ),
                                                blendMode = BlendMode.DstIn,
                                            )
                                        }
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(Color.Black, Color.Transparent),
                                                startY = size.height - bottomFadePx,
                                                endY = size.height,
                                            ),
                                            topLeft = Offset(0f, size.height - bottomFadePx),
                                            size = Size(size.width, bottomFadePx),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                    .progressiveBlur(blurRadius = 40f, height = topFadePx, direction = BlurDirection.TOP, showGradientOverlay = false)
                                    .progressiveBlur(blurRadius = 14f, height = bottomFadePx, direction = BlurDirection.BOTTOM, showGradientOverlay = false),
                            ) {
                                if (!wide) {
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            // The content runs continuously behind the hero card and is
                                            // blurred by it. No clip: a hard cut at the card's edge read
                                            // as a rendering fault, which is what it was.
                                            .hazeSource(glassHaze)
                                            .verticalScroll(scrollState)
                                            .perfSection("page")
                                            .padding(top = with(density) { topPx.toDp() } + 47.dp)
                                            .navigationBarsPadding()
                                            .padding(bottom = if (advice != null) 96.dp else 40.dp),
                                        verticalArrangement = Arrangement.spacedBy(20.dp),
                                    ) {
                                        TimedSection("alerts") { AlertsSection(snapshot.activeAlerts().sortedByDescending { it.severity.ordinal }, palette) }
                                        TimedSection("nowcast") { NowcastBanner(snapshot, palette, Modifier.padding(horizontal = SIDE_PADDING)) }
                                        TimedSection("changes") { ChangesBanner(units, palette, Modifier.padding(horizontal = SIDE_PADDING)) }
                                        TimedSection("hourly") { HourlySection(snapshot, units.temperature, palette, units = units) }
                                        if (MainSection.TREND in visibleSections) TimedSection("trend") { TrendSection(snapshot, units, palette, Modifier.padding(horizontal = SIDE_PADDING)) }
                                        snapshot.upcomingDays().takeIf { it.isNotEmpty() }
                                            ?.let { TimedSection("daily") { DailySection(it, units, palette, Modifier.padding(horizontal = SIDE_PADDING)) } }
                                        if (MainSection.DETAILS in visibleSections) TimedSection("details") { DetailsSection(snapshot, units, palette, Modifier.padding(horizontal = SIDE_PADDING)) }
                                        if (MainSection.ACTIVITIES in visibleSections) ActivitySection(snapshot, units, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                        if (MainSection.RADAR in visibleSections) TimedSection("radar") { RadarSection(state.snapshot ?: snapshot, units, palette, Modifier.padding(horizontal = SIDE_PADDING)) }
                                        if (MainSection.AIR_QUALITY in visibleSections) TimedSection("aqi") { AqiSection(state.snapshot ?: snapshot, palette, Modifier.padding(horizontal = SIDE_PADDING)) }
                                        if (MainSection.MARINE in visibleSections) MarineSection(state.snapshot ?: snapshot, units, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                        if (MainSection.RIVER in visibleSections) RiverSection(state.snapshot ?: snapshot, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                        if (MainSection.HISTORY in visibleSections) HistorySection(state.snapshot ?: snapshot, units, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                        if (MainSection.SUN in visibleSections) SunSection(snapshot, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                        if (MainSection.SKY_EVENTS in visibleSections) SkyEventsSection(snapshot, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                        if (MainSection.PLACES in visibleSections) TimedSection("places") { PlacesSection(snapshot, units, palette, ::selectPlace, Modifier.padding(horizontal = SIDE_PADDING)) }
                                        ConfidencePill(state.snapshot ?: snapshot, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                        Footer(
                                            modifier = Modifier.padding(horizontal = SIDE_PADDING).rainSurface("footer"),
                                            snapshot = snapshot,
                                            error = state.error,
                                            palette = palette,
                                            refreshing = state.loading,
                                            onRefresh = {
                                                HapticUtil.performVirtualKeyHaptic(view)
                                                scope.launch { WeatherRepository.refresh(context, force = true) }
                                            },
                                            onOpenSettings = onOpenSettings,
                                            onShare = { showShare = true },
                                        )
                                    }
                                } else {
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            .hazeSource(glassHaze)
                                            .verticalScroll(scrollState)
                                            .navigationBarsPadding()
                                            .padding(bottom = if (advice != null) 96.dp else 40.dp),
                                    ) {
                                        val gapPx = with(density) { 20.dp.roundToPx() }
                                        val slackPx = with(density) { 48.dp.roundToPx() }
                                        val placedLeft = remember { HashMap<MainSection, Boolean>() }
                                        val floatingSections = BALANCED_SECTIONS.filter { it in visibleSections }
                                        var left = leftFixedBottom.intValue
                                        var right = rightFixedBottom.intValue + footerHeight.intValue + gapPx +
                                            (if (MainSection.PLACES in visibleSections) placesHeight.intValue else 0)
                                        val leftSections = mutableListOf<MainSection>()
                                        val rightSections = mutableListOf<MainSection>()
                                        // Greedy fill of the shorter column; the slack keeps a card where it is when the columns are nearly level.
                                        floatingSections.forEach { section ->
                                            val height = sectionHeights[section] ?: 0
                                            val previous = placedLeft[section]
                                            val goLeft = if (previous != null && abs(left - right) < slackPx) previous else left <= right
                                            placedLeft[section] = goLeft
                                            if (goLeft) {
                                                leftSections += section
                                                left += height
                                            } else {
                                                rightSections += section
                                                right += height
                                            }
                                        }
                                        val balancedSection: @Composable (MainSection) -> Unit = { section ->
                                            Box(Modifier.onSizeChanged { sectionHeights[section] = it.height }) {
                                                val sectionModifier = Modifier.padding(top = 20.dp).padding(horizontal = SIDE_PADDING)
                                                val live = state.snapshot ?: snapshot
                                                when (section) {
                                                    MainSection.SUN -> SunSection(snapshot, palette, sectionModifier)
                                                    MainSection.SKY_EVENTS -> SkyEventsSection(snapshot, palette, sectionModifier)
                                                    MainSection.HISTORY -> HistorySection(live, units, palette, sectionModifier)
                                                    MainSection.ACTIVITIES -> ActivitySection(snapshot, units, palette, sectionModifier)
                                                    MainSection.RADAR -> RadarSection(live, units, palette, sectionModifier.perfSection("radar"))
                                                    MainSection.AIR_QUALITY -> AqiSection(live, palette, sectionModifier)
                                                    MainSection.MARINE -> MarineSection(live, units, palette, sectionModifier)
                                                    MainSection.RIVER -> RiverSection(live, palette, sectionModifier)
                                                    else -> Unit
                                                }
                                            }
                                        }
                                        Row(Modifier.fillMaxWidth()) {
                                            Column(
                                                Modifier
                                                    .weight(leftFraction)
                                                    .padding(top = with(density) { topPx.toDp() } + 47.dp),
                                            ) {
                                                Column(
                                                    Modifier.onGloballyPositioned { leftFixedBottom.intValue = (it.positionInRoot().y + it.size.height).roundToInt() },
                                                    verticalArrangement = Arrangement.spacedBy(20.dp),
                                                ) {
                                                    AlertsSection(snapshot.activeAlerts().sortedByDescending { it.severity.ordinal }, palette)
                                                    NowcastBanner(snapshot, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                                    ChangesBanner(units, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                                    snapshot.upcomingDays().takeIf { it.isNotEmpty() }
                                                        ?.let { DailySection(it, units, palette, Modifier.padding(horizontal = SIDE_PADDING)) }
                                                }
                                                leftSections.forEach { section -> key(section) { balancedSection(section) } }
                                            }
                                            if (hingeFraction > 0f) Spacer(Modifier.weight(hingeFraction))
                                            Column(
                                                Modifier
                                                    .weight((1f - leftFraction - hingeFraction).coerceAtLeast(0.05f))
                                                    .statusBarsPadding()
                                                    .padding(top = 28.dp),
                                            ) {
                                                Column(
                                                    Modifier.onGloballyPositioned { rightFixedBottom.intValue = (it.positionInRoot().y + it.size.height).roundToInt() },
                                                    verticalArrangement = Arrangement.spacedBy(20.dp),
                                                ) {
                                                    HourlySection(snapshot, units.temperature, palette, units = units)
                                                    if (MainSection.TREND in visibleSections) TrendSection(snapshot, units, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                                    if (MainSection.DETAILS in visibleSections) DetailsSection(snapshot, units, palette, Modifier.padding(horizontal = SIDE_PADDING))
                                                }
                                                rightSections.forEach { section -> key(section) { balancedSection(section) } }
                                                if (MainSection.PLACES in visibleSections) {
                                                    PlacesSection(snapshot, units, palette, ::selectPlace, Modifier.onSizeChanged { placesHeight.intValue = it.height }.padding(top = 20.dp).padding(horizontal = SIDE_PADDING))
                                                }
                                                ConfidencePill(state.snapshot ?: snapshot, palette, Modifier.padding(top = 20.dp).padding(horizontal = SIDE_PADDING))
                                                Footer(
                                                    modifier = Modifier
                                                        .padding(top = 20.dp)
                                                        .onSizeChanged { footerHeight.intValue = it.height }
                                                        .padding(horizontal = SIDE_PADDING)
                                                        .rainSurface("footer"),
                                                    snapshot = snapshot,
                                                    error = state.error,
                                                    palette = palette,
                                                    refreshing = state.loading,
                                                    onRefresh = {
                                                        HapticUtil.performVirtualKeyHaptic(view)
                                                        scope.launch { WeatherRepository.refresh(context, force = true) }
                                                    },
                                                    onOpenSettings = onOpenSettings,
                                                    onShare = { showShare = true },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (timelineActive && immersive) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .timelineGestures(
                                            timeline = timeline,
                                            scope = scope,
                                            stepPx = (rootWidthPx.intValue / TIMELINE_STEPS_PER_SCREEN).coerceAtLeast(1f),
                                            onVerticalDrag = { dy -> ambient.floatValue = (ambient.floatValue + dy / ambientRangePx).coerceIn(0f, 1f) },
                                            onVerticalEnd = {
                                                scope.launch { settleAmbient(ambient, if (ambient.floatValue > 0.5f) 1f else 0f, compatibility) }
                                            },
                                        ),
                                )
                            }
                            val showAmbientForecast = settings.isAmbientForecastEnabled() && !timelineActive &&
                                ambientForecastFits(rootHeightPx.intValue, ambientClockPx.intValue, ambientForecastPx.intValue)
                            Column(
                                Modifier
                                    .align(if (wide) Alignment.TopStart else Alignment.TopCenter)
                                    .then(if (wide) Modifier.fillMaxWidth(lerp(leftFraction, 1f, ambient.floatValue)) else Modifier.fillMaxWidth())
                                    .graphicsLayer {
                                        if (wide && ambient.floatValue == 0f) translationY = -scrollState.value.toFloat()
                                    }
                                    .onSizeChanged { if (ambient.floatValue == 0f) topPx = it.height.toFloat() }
                                    .statusBarsPadding(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val progress = collapse.floatValue
                                Spacer(Modifier.height(14.dp))
                                Box(Modifier.foldAway(maxOf(((progress - 0.25f) / 0.5f).coerceIn(0f, 1f), ambient.floatValue))) {
                                    LocationChip(snapshot, palette, Modifier.padding(horizontal = SIDE_PADDING), onClick = { showLocations = true })
                                }
                                val ambientInset = WindowInsets.statusBars.getTop(density) + with(density) { 14.dp.roundToPx() }
                                Header(
                                    snapshot,
                                    units.temperature,
                                    palette,
                                    progress,
                                    ambient.floatValue,
                                    Modifier
                                        .perfSection("header")
                                        .padding(horizontal = SIDE_PADDING)
                                        // The card surface is for the card, not for the ambient view.
                                        // In the ambient state the hero is full bleed and is translated
                                        // by the centring, so a border there drew a line across the sky
                                        // and ran off the edge. It flips once, at zero, rather than
                                        // recomposing on every frame of the transition.
                                        .then(if (cardBorderShown) Modifier.glassCardSurface(glassState.cardStyle, glassHaze, glassState) else Modifier)
                                        // Registered like the cards below it, so the sky, the clouds and
                                        // the rain are masked out of it instead of painting over its
                                        // top edge. A cloud glyph was sitting half above the card.
                                        .rainSurface("hero")
                                        .padding(vertical = 18.dp)
                                        .ambientCenter(
                                            ambient.floatValue,
                                            (rootHeightPx.intValue - ambientInset * 2).coerceAtLeast(0),
                                            rememberAnimatedAvailable(
                                                ambientAvailable(rootHeightPx.intValue, ambientClockPx.intValue, if (showAmbientForecast || timelineActive) ambientForecastPx.intValue else 0),
                                            ),
                                        ),
                                )
                            }
                            if (ambient.floatValue > 0f) {
                                AmbientClock(
                                    { ambient.floatValue },
                                    palette,
                                    Modifier.align(Alignment.TopCenter).onSizeChanged { ambientClockPx.intValue = it.height },
                                    timeMillis = presentation.clockLabel.takeIf { timelineActive },
                                    showReturn = timelineActive && showTimelineReturn,
                                    atNow = presentation.timelineAtNow,
                                    onReturn = {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        timeline.animateTo(scope, 0f)
                                    },
                                )
                                if (timelineActive) {
                                    TimelineRain(
                                        { ambient.floatValue },
                                        snapshot?.chanceOfRain,
                                        palette,
                                        Modifier.align(Alignment.BottomCenter).onSizeChanged { ambientForecastPx.intValue = it.height },
                                    )
                                }
                                if (showAmbientForecast) {
                                    AmbientForecast({ ambient.floatValue }, snapshot, units.temperature, palette, Modifier.align(Alignment.BottomCenter).onSizeChanged { ambientForecastPx.intValue = it.height })
                                }
                            }
                        }
                    }
                }
            AiAdviceFab(advice, visible = snapshot != null && !immersive && !sheetOpen && !mapHost.active, palette = palette)
            mapHost.content?.invoke()
            if (showShare && snapshot != null) {
                ShareSheet(snapshot, units, palette, effectSpec, onDismiss = { showShare = false })
            }
        }
        }
    }
}

internal fun skyState(snapshot: WeatherSnapshot, now: Long): Pair<Float, Boolean>? {
    val rise = snapshot.extras?.sunriseMillis ?: return null
    val set = snapshot.extras?.sunsetMillis ?: return null
    val day = 24 * 60 * 60_000L
    val shift = Math.floorDiv(now - rise, day) * day
    val r = rise + shift
    val s = set + shift
    val isSun = now in r..s
    val t = when {
        isSun -> (now - r).toFloat() / (s - r).coerceAtLeast(1L)
        now > s -> (now - s).toFloat() / ((r + day) - s).coerceAtLeast(1L)
        else -> (now - (s - day)).toFloat() / (r - (s - day)).coerceAtLeast(1L)
    }.coerceIn(0f, 1f)
    return t to isSun
}

internal val SKY_HEIGHT = 360.dp

@Composable
internal fun SkyBody(snapshot: WeatherSnapshot, now: () -> Long, collapse: () -> Float, rise: () -> Float = { 1f }) {
    val hide = (1f - collapse() * 1.6f).coerceIn(0f, 1f)
    if (hide <= 0f) return
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(SKY_HEIGHT)
            .graphicsLayer { translationY = -collapse() * 60.dp.toPx() },
    ) {
        drawSkyBody(snapshot, now(), hide, rise())
    }
}

internal fun DrawScope.drawSkyBody(snapshot: WeatherSnapshot, time: Long, hide: Float = 1f, rise: Float = 1f) {
    val (t, isSun) = skyState(snapshot, time) ?: return
    val color = if (isSun) Color(0xFFFFE2A8) else Color(0xFFE6ECFF)
    val moonPhase = snapshot.moonPhaseAt(time)
    val shown = t * rise
    val horizonFade = (minOf(shown, 1f - shown) / 0.1f).coerceIn(0f, 1f)
    val x = size.width * (0.9f - 0.8f * shown)
    val y = size.height * 0.66f - size.height * 0.4f * kotlin.math.sin(Math.PI.toFloat() * shown)
    val alpha = 0.5f * hide * horizonFade
    val glowRadius = 110.dp.toPx()
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha * 0.55f), Color.Transparent),
            center = Offset(x, y),
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = Offset(x, y),
    )
    if (isSun) {
        drawCircle(color.copy(alpha = alpha * 0.7f), radius = 20.dp.toPx(), center = Offset(x, y))
    } else {
        drawMoonPhase(Offset(x, y), 20.dp.toPx(), moonPhase, color, litAlpha = alpha * 0.8f, darkAlpha = alpha * 0.16f)
    }
}

internal val LocalRainSurfaces = androidx.compose.runtime.staticCompositionLocalOf<SnapshotStateMap<String, RainSurfaceSource>?> { null }

internal class RainSurfaceSource(val corner: Float, val mask: (() -> Rect)?) {
    var coordinates: LayoutCoordinates? = null

    fun resolve(key: String): RainSurface? {
        val c = coordinates?.takeIf { it.isAttached } ?: return null
        val position = c.positionInRoot()
        val local = Rect(Offset.Zero, Size(c.size.width.toFloat(), c.size.height.toFloat()))
        val visible = (mask?.invoke()?.intersect(local) ?: local).translate(position)
        if (visible.width <= 0f || visible.height <= 0f) return null
        return RainSurface(key, visible, corner, position.x, local.width)
    }
}

@Composable
internal fun Modifier.rainSurface(key: String, corner: Dp = 28.dp, mask: (() -> Rect)? = null): Modifier {
    val registry = LocalRainSurfaces.current ?: return this
    val cornerPx = with(LocalDensity.current) { corner.toPx() }
    val source = remember(key, cornerPx) { RainSurfaceSource(cornerPx, mask) }
    DisposableEffect(key, source) {
        registry[key] = source
        onDispose { registry.remove(key) }
    }
    return this.onGloballyPositioned { source.coordinates = it }
}

internal val SIDE_PADDING = 20.dp
private val BALANCED_SECTIONS = listOf(
    MainSection.ACTIVITIES,
    MainSection.SUN,
    MainSection.SKY_EVENTS,
    MainSection.RADAR,
    MainSection.AIR_QUALITY,
    MainSection.MARINE,
    MainSection.RIVER,
    MainSection.HISTORY,
)
private const val CONTENT_FADE_MS = 500
private const val EFFECTS_DELAY_MS = 450L
private const val EFFECTS_FADE_MS = 1800
private const val REFRESH_DELAY_MS = 600L
private val COLLAPSE_RANGE = 520.dp

/**
 * 0 while the header is fully expanded, 1 once it has collapsed, with a smooth shoulder so the
 * isolation layer arrives with the collapse instead of snapping on at the end of it.
 */
internal fun headerIsolationRamp(collapse: Float): Float {
    val t = ((collapse - 0.04f) / 0.36f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
private const val QUARTER_HOUR_MS = 15 * 60_000L
private const val TIMELINE_STEPS_PER_SCREEN = 4f
private val TIMELINE_RETURN_SIZE = 48.dp
private const val TWO_PANE_MIN_WIDTH_DP = 840

@Composable
private fun rememberVerticalFold(): State<android.graphics.Rect?> {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    return produceState<android.graphics.Rect?>(null, activity) {
        if (activity == null) return@produceState
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
            value = info.displayFeatures
                .filterIsInstance<FoldingFeature>()
                .firstOrNull { it.isSeparating && it.orientation == FoldingFeature.Orientation.VERTICAL }
                ?.bounds
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
private const val TWO_PANE_LEFT_WEIGHT = 0.5f
private const val COMBINE_AT = 0.9f
private const val HEADER_EXTRAS_DP = 170f

@Composable
private fun LocationChip(snapshot: WeatherSnapshot, palette: WeatherPalette, modifier: Modifier, onClick: () -> Unit) {
    val view = LocalView.current
    val place = listOf(PlaceNames.displayName(snapshot.locationName), PlaceNames.displayName(snapshot.region))
        .filter { it.isNotBlank() }.joinToString(", ")
        .ifBlank { stringResource(R.string.weather_choose_location) }
    AssistChip(
        onClick = {
            HapticUtil.performVirtualKeyHaptic(view)
            onClick()
        },
        modifier = modifier,
        label = { Text(place, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
        leadingIcon = { Icon(painterResource(R.drawable.rounded_location_on_24), null, modifier = Modifier.size(20.dp)) },
        shape = CircleShape,
        border = null,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = palette.card,
            labelColor = palette.onBase,
            leadingIconContentColor = palette.accent,
        ),
    )
}

internal fun Modifier.foldAway(fraction: Float): Modifier =
    this
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, (placeable.height * (1f - fraction)).roundToInt()) {
                if (fraction < 1f / 1.4f) placeable.placeRelative(0, 0)
            }
        }
        .graphicsLayer { alpha = (1f - fraction * 1.4f).coerceIn(0f, 1f) }

private val temperatureFonts = ConcurrentHashMap<Int, FontFamily>()

@OptIn(ExperimentalTextApi::class)
internal fun temperatureFont(widthAxis: Int, weightAxis: Int): FontFamily =
    temperatureFonts.getOrPut(widthAxis * 10_000 + weightAxis) {
        FontFamily(
            Font(
                R.font.google_sans_flex,
                weight = FontWeight(weightAxis),
                variationSettings = FontVariation.Settings(
                    FontVariation.width(widthAxis.toFloat()),
                    FontVariation.weight(weightAxis),
                    FontVariation.Setting("ROND", 100f),
                ),
            ),
        )
    }

@Composable
internal fun Header(snapshot: WeatherSnapshot, unit: TemperatureUnit, palette: WeatherPalette, progress: Float, ambient: Float, modifier: Modifier, decimals: Int = 0, degreeLift: Float = 0f, showDegree: Boolean = true) {
    val context = LocalContext.current
    val number =
        WeatherFormat.temperature(snapshot.tempC, unit, decimals)
            .replace(Char(0x2066).toString(), "")
            .replace(Char(0x2069).toString(), "")
            .removeSuffix("°")
    var previousNumber by remember { mutableStateOf(number) }
    val numberRising = (number.toIntOrNull() ?: 0) >= (previousNumber.toIntOrNull() ?: 0)
    SideEffect { previousNumber = number }
    
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val fontScale = LocalDensity.current.fontScale
    
    val heightCap = ((screenHeightDp * 0.6f - HEADER_EXTRAS_DP) / 0.86f / fontScale).coerceAtLeast(64f)
    // His current app, measured from the screenshots he sent on 13 December: the reading is 628 px
    // tall in an 884 px frame with a stroke 0.020 of that, which is this face at its lightest. An
    // earlier recording showed a smaller bold reading; that recording is superseded.
    val expanded = minOf(if (number.length >= 3) 290f else 390f, heightCap)
    // The lightest weight and the narrow width at rest, which is what his current app shows: a
    // stroke 0.020 of the cap. It eases to the bold condensed state as the header collapses.
    val weightAxis = lerp(1f, 800f, progress).roundToInt()
    val widthAxis = lerp(52f, 125f, progress).roundToInt()
    // Arabic reads the reading in the app's own bundled face at a real weight. The variable Latin
    // face at its lightest axis is what made the big number look like a hairline in the device font.
    // The digits are the upstream face in both languages, per the owner's rule, so the hero uses
    // their variable font exactly as upstream's Header does.
    val font = temperatureFont(widthAxis, weightAxis)
    // The sign is drawn at 0.44 of the digit size, so at the same weight its stroke is less than
    // half theirs and reads as a speck. Measured on the device: the digits carry 12-13px strokes
    // at the expanded hero, and a 250 face puts the sign's stroke at the same 13px.
    val degreeWeight = maxOf(250, weightAxis)
    val degreeFont = temperatureFont(widthAxis, degreeWeight)
    val ambientMax = screenHeightDp * 0.72f / 0.86f / fontScale
    val letterSpacing = lerp(lerp(-14f, -1f, progress), -14f * ambientMax / 390f, ambient)
    val textMeasurer = rememberTextMeasurer()
    val hazeStrength = ((snapshot.tempC - 30.0) / 12.0).toFloat().coerceIn(0f, 1f) * (1f - progress * 5f).coerceIn(0f, 1f)
    var combined by remember { mutableStateOf(false) }
    if (progress >= COMBINE_AT) combined = true else if (progress < COMBINE_AT - 0.08f) combined = false
    val morph by animateFloatAsState(if (combined) 1f else 0f, tween(320), label = "weatherHeaderMorph")
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val size = fitDigitSize(textMeasurer, number, font, letterSpacing, lerp(lerp(expanded, 44f, progress), ambientMax, ambient), constraints.maxWidth * DIGITS_MAX_WIDTH_FRACTION).sp
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(lerp(20f, 0f, progress).dp))
            TemperatureAndCondition(
                progress = morph,
                gap = lerp(4f, 16f, morph).dp,
                digits = {
                    // One text run, not three positioned boxes: the digits and the degree are
                    // laid out together, so nothing can clip the sign or leave it off-screen.
                    // A number is not a sentence either, so it stays left to right in Arabic.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        val reading = remember(number, size, letterSpacing, degreeFont, showDegree) {
                            buildAnnotatedString {
                                append(number)
                                if (showDegree) {
                                    withStyle(
                                        SpanStyle(
                                            // The expanded hero runs at weight 1, which draws the
                                            // degree as a hairline that reads as a speck. The sign
                                            // gets its own weight so it stays legible.
                                            fontFamily = degreeFont,
                                            fontSize = size * 0.30f,
                                            baselineShift = BaselineShift.Superscript,
                                        ),
                                    ) {
                                        append("°")
                                    }
                                }
                            }
                        }
                        AnimatedContent(
                            targetState = number,
                            transitionSpec = {
                                val sign = if (numberRising) 1 else -1
                                (slideInVertically { sign * it } + fadeIn()) togetherWith
                                    (slideOutVertically { -sign * it } + fadeOut())
                            },
                            label = "headerReading",
                        ) {
                            Text(
                                text = reading,
                                color = palette.onBase,
                                maxLines = 1,
                                softWrap = false,
                                style =
                                    TextStyle(
                                        fontFamily = font,
                                        fontSize = size,
                                        lineHeight = size * 0.86f,
                                        letterSpacing = letterSpacing.sp,
                                    ),
                                modifier = Modifier.heatHaze(hazeStrength).testTag(HERO_READING_TAG),
                            )
                        }
                    }
                },
                condition = {
                    AnimatedContent(
                        // Same source as the hourly row: the sun times, not a flag on the current
                        // conditions, so the hero icon cannot disagree with the hours below it.
                        targetState = Triple(snapshot.condition, snapshot.isDayAt(), conditionLabel(context, snapshot.condition)),
                        transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
                        label = "headerCondition",
                    ) { (condition, isDay, text) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WeatherIcon(condition, isDay, palette.accent, Modifier.size(32.dp))
                            Text(text, color = palette.onBase, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
            )
            // The high/low and feels-like line folds away rather than disappearing from the code. The
            // owner's Overcast rests with this already folded, so the resting screen is condition then
            // hour strip, and the line keeps the same foldAway behaviour during the scroll.
            Column(Modifier.foldAway(maxOf(1f - (progress / 0.5f).coerceIn(0f, 1f), ambient))) {
                Spacer(Modifier.height(6.dp))
                Text(
                    listOf(
                        stringResource(R.string.weather_high_low, WeatherFormat.temperature(snapshot.todayHighC(), unit, decimals), WeatherFormat.temperature(snapshot.todayLowC(), unit, decimals)),
                        stringResource(R.string.weather_feels_like, WeatherFormat.temperature(snapshot.feelsLikeC, unit, decimals)),
                    ).joinToString(" · "),
                    color = palette.onBaseMuted,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

private const val DIGITS_MAX_WIDTH_FRACTION = 0.95f

/** The hero reading's own node, so a test can assert on the text and on its pixels alone. */
internal const val HERO_READING_TAG = "heroReading"

private fun fitDigitSize(
    measurer: TextMeasurer,
    number: String,
    font: FontFamily,
    letterSpacing: Float,
    sizeSp: Float,
    maxWidthPx: Float,
): Float {
    if (maxWidthPx <= 0f) return sizeSp
    var size = sizeSp
    repeat(3) {
        val digits = measurer.measure(
            number,
            TextStyle(fontFamily = font, fontSize = size.sp, letterSpacing = letterSpacing.sp),
            maxLines = 1,
            softWrap = false,
        ).size.width
        val degree = measurer.measure(
            "\u00b0",
            TextStyle(fontFamily = font, fontSize = (size * 0.42f).sp),
            maxLines = 1,
            softWrap = false,
        ).size.width
        val total = digits + 2 * degree
        if (total <= maxWidthPx) return size
        size *= maxWidthPx / total
    }
    return size
}

@Composable
private fun TemperatureAndCondition(
    progress: Float,
    gap: Dp,
    digits: @Composable () -> Unit,
    condition: @Composable () -> Unit,
) {
    Layout(content = { digits(); condition() }) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val d = measurables[0].measure(loose)
        val cMax = lerp(constraints.maxWidth.toFloat(), (constraints.maxWidth - d.width - gapPx).coerceAtLeast(0).toFloat(), progress).roundToInt()
        val c = measurables[1].measure(loose.copy(maxWidth = cMax))
        val width = constraints.maxWidth
        val expandedHeight = d.height + gapPx + c.height
        val collapsedHeight = maxOf(d.height, c.height)
        val height = lerp(expandedHeight.toFloat(), collapsedHeight.toFloat(), progress).roundToInt()
        val total = d.width + gapPx + c.width
        val collapsedStart = (width - total) / 2
        layout(width, height) {
            val dx = lerp(((width - d.width) / 2).toFloat(), collapsedStart.toFloat(), progress).roundToInt()
            val dy = lerp(0f, ((collapsedHeight - d.height) / 2).toFloat(), progress).roundToInt()
            val cx = lerp(((width - c.width) / 2).toFloat(), (collapsedStart + d.width + gapPx).toFloat(), progress).roundToInt()
            val cy = lerp((d.height + gapPx).toFloat(), ((collapsedHeight - c.height) / 2).toFloat(), progress).roundToInt()
            d.placeRelative(dx, dy)
            c.placeRelative(cx, cy)
        }
    }
}

@Composable
private fun DegreeSign(digitSize: TextUnit, font: FontFamily, color: Color, liftFraction: Float = 0f) {
    val size = digitSize * 0.42f
    // The digits are drawn with a tight line height, so their glyphs sit above the top of
    // their line box. Aligning the two boxes at the top therefore drops the degree sign to
    // the middle of the number; lift it back up to the digits' shoulder.
    val lift = with(LocalDensity.current) { (size.toPx() * liftFraction).toDp() }
    Text(
        "°",
        color = color,
        fontFamily = font,
        fontSize = size,
        lineHeight = size,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.offset(y = -lift),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertsSection(alerts: List<WeatherAlert>, palette: WeatherPalette) {
    when {
        alerts.isEmpty() -> Unit
        alerts.size == 1 -> {
            val alert = alerts.first()
            AlertCard(
                alert,
                palette,
                Modifier
                    .padding(horizontal = SIDE_PADDING)
                    .rainSurface("alert:${alert.id}")
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge),
                compact = false,
            )
        }

        else -> BoxWithConstraints(Modifier.fillMaxWidth()) {
            val spacing = 4.dp
            val smallItemWidth = 44.dp
            val carouselState = rememberCarouselState { alerts.size }
            HorizontalMultiBrowseCarousel(
                state = carouselState,
                preferredItemWidth = maxWidth - SIDE_PADDING * 2 - smallItemWidth - spacing,
                itemSpacing = spacing,
                minSmallItemWidth = smallItemWidth,
                maxSmallItemWidth = smallItemWidth,
                contentPadding = PaddingValues(horizontal = SIDE_PADDING),
                modifier = Modifier.fillMaxWidth().height(ALERT_CAROUSEL_HEIGHT),
            ) { index ->
                val alert = alerts[index]
                AlertCard(
                    alert,
                    palette,
                    Modifier
                        .rainSurface("alert:${alert.id}", mask = { carouselItemDrawInfo.maskRect })
                        .fillMaxSize()
                        .maskClip(MaterialTheme.shapes.extraLarge),
                    compact = true,
                )
            }
        }
    }
}

private val ALERT_CAROUSEL_HEIGHT = 190.dp

@Composable
private fun AlertCard(alert: WeatherAlert, palette: WeatherPalette, modifier: Modifier, compact: Boolean) {
    val context = LocalContext.current
    val alertColor = MaterialTheme.colorScheme.error
    Column(
        modifier
            .background(alertColor.copy(alpha = 0.22f))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(R.drawable.rounded_warning_24), null, tint = alertColor, modifier = Modifier.size(24.dp))
            Text(
                alert.event,
                color = palette.onBase,
                style = MaterialTheme.typography.titleMedium,
                maxLines = if (compact) 1 else Int.MAX_VALUE,
                softWrap = !compact,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        alert.expiresMillis?.let {
            Text(
                stringResource(R.string.weather_alert_until, formatTime(context, it)),
                color = palette.onBaseMuted,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (alert.headline != alert.event) {
            Text(
                alert.headline,
                color = palette.onBase,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (compact) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (alert.description.isNotBlank()) {
            Text(
                alert.description,
                color = palette.onBaseMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (compact) 3 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HourlySection(
    snapshot: WeatherSnapshot,
    unit: TemperatureUnit,
    palette: WeatherPalette,
    surfacePrefix: String = "hourly",
    units: WeatherUnits? = null,
) {
    val context = LocalContext.current
    val nowText = stringResource(R.string.timeline_now)
    var selectedHour by remember { mutableStateOf<HourlyForecast?>(null) }
    val now by rememberMinuteClock()
    val hours = remember(snapshot, now) { snapshot.upcomingHours(now) }
    if (hours.isEmpty()) return
    val carouselState = key(hours.size) { rememberCarouselState { hours.size } }
    // The card holds a label, an icon, a reading and a rain chance in a fixed height. At a larger
    // system font scale that content no longer fits, and the label at the top is what gets clipped
    // first. The height follows the font scale, capped so a very large scale cannot swallow the page.
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
    Column {
        HorizontalMultiBrowseCarousel(
            state = carouselState,
            preferredItemWidth = 104.dp,
            itemSpacing = 4.dp,
            contentPadding = PaddingValues(horizontal = SIDE_PADDING),
            modifier = Modifier.fillMaxWidth().height(176.dp * fontScale),
        ) { index ->
            val hour = hours[index]
            Column(
                Modifier
                    .rainSurface("$surfacePrefix:$index", mask = { carouselItemDrawInfo.maskRect })
                    .fillMaxSize()
                    .maskClip(MaterialTheme.shapes.extraLarge)
                    .background(palette.card)
                    .then(if (units != null) Modifier.clickable { selectedHour = hour } else Modifier)
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    hourStripLabel(now, hour.timeMillis, formatHour(context, hour.timeMillis, snapshot.timeZone()), nowText),
                    color = palette.onBaseMuted,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                )
                WeatherIcon(hour.condition, hourIsDay(snapshot, hour), palette.accent, Modifier.size(32.dp))
                Text(WeatherFormat.temperature(hour.tempC, unit), color = palette.onBase, style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false)
                Text(
                    if (hour.chanceOfRain > 0) "${hour.chanceOfRain}%" else " ",
                    color = palette.accent,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
    val hourForSheet = selectedHour
    if (hourForSheet != null && units != null) {
        ForecastDetailSheet(
            title = formatHour(context, hourForSheet.timeMillis),
            details = remember(hourForSheet, units) { hourDetails(context, hourForSheet, units) },
            palette = palette,
            onDismiss = { selectedHour = null },
        )
    }
}

@Composable
private fun DailySection(days: List<DailyForecast>, units: WeatherUnits, palette: WeatherPalette, modifier: Modifier) {
    val context = LocalContext.current
    val unit = units.temperature
    var selectedDay by remember { mutableStateOf<Pair<String, DailyForecast>?>(null) }
    val todayLabel = stringResource(R.string.weather_detail_today)
    val low = days.minOf { it.lowC }
    val high = days.maxOf { it.highC }
    val span = (high - low).coerceAtLeast(1.0)
    Column(modifier) {
        RoundedCardContainer(modifier = Modifier.rainSurface("daily"), spacing = 2.dp, cornerRadius = 28.dp) {
            days.forEachIndexed { index, day ->
                Surface(
                    onClick = { selectedDay = (if (index == 0) todayLabel else dayName(day.dayMillis)) to day },
                    color = palette.card,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BoxWithConstraints(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    // On a tablet the left pane is narrower than this row's fixed parts, so the
                    // range bar is the first thing to go and the readings never wrap.
                    val showBar = maxWidth >= 330.dp
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            if (index == 0) stringResource(R.string.weather_detail_today) else dayName(day.dayMillis),
                            color = palette.onBase,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.width(64.dp),
                            maxLines = 1,
                        )
                        WeatherIcon(day.condition, true, palette.accent, Modifier.size(26.dp))
                        Text(
                            if (day.chanceOfRain > 0) "${day.chanceOfRain}%" else "",
                            color = palette.accent,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(36.dp),
                        )
                        Text(
                            WeatherFormat.temperature(day.lowC, unit),
                            color = palette.onBaseMuted,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.widthIn(min = 38.dp),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (showBar) {
                            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                                val start = ((day.lowC - low) / span).toFloat().coerceIn(0f, 1f)
                                val end = ((day.highC - low) / span).toFloat().coerceIn(start, 1f)
                                Row(Modifier.matchParentSize()) {
                                    if (start > 0f) Spacer(Modifier.weight(start))
                                    Box(Modifier.weight((end - start).coerceAtLeast(0.05f)).fillMaxHeight().clip(CircleShape).background(palette.accent))
                                    if (end < 1f) Spacer(Modifier.weight(1f - end))
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        Text(
                            WeatherFormat.temperature(day.highC, unit),
                            color = palette.onBase,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.widthIn(min = 38.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    }
                }
            }
        }
    }
    selectedDay?.let { (title, day) ->
        ForecastDetailSheet(
            title = title,
            details = remember(day, units) { dayDetails(context, day, units) },
            palette = palette,
            onDismiss = { selectedDay = null },
        )
    }
}

internal class Detail(val slot: WeatherDetailSlot, val label: Int, val value: String)

@Composable
private fun DetailsSection(snapshot: WeatherSnapshot, units: WeatherUnits, palette: WeatherPalette, modifier: Modifier) {
    val context = LocalContext.current
    val extras = snapshot.extras
    val insight = rememberInsights(snapshot)
    val details = buildList {
        snapshot.humidity?.let { add(Detail(WeatherDetailSlot.HUMIDITY, R.string.weather_detail_humidity, "$it%")) }
        vsUsualDetail(context, snapshot, units, insight)?.let { add(it) }
        snapshot.chanceOfRain?.let { add(Detail(WeatherDetailSlot.RAIN_CHANCE, R.string.weather_detail_rain_chance, "$it%")) }
        extras?.precipitationMm?.let {
            add(Detail(WeatherDetailSlot.PRECIPITATION, R.string.weather_detail_precipitation, WeatherFormat.precipitation(it, units.precipitation)))
        }
        extras?.uvIndex?.let { add(Detail(WeatherDetailSlot.UV, R.string.weather_detail_uv, it.roundToInt().toString())) }
        extras?.pressureHpa?.let {
            add(Detail(WeatherDetailSlot.PRESSURE, R.string.weather_detail_pressure, WeatherFormat.pressure(it, units.pressure)))
        }
        extras?.visibilityKm?.let {
            add(Detail(WeatherDetailSlot.VISIBILITY, R.string.weather_detail_visibility, WeatherFormat.distance(it, units.distance)))
        }
        extras?.dewPointC?.let { add(Detail(WeatherDetailSlot.DEW_POINT, R.string.weather_detail_dew_point, units.temperature(it))) }
        extras?.cloudCover?.let { add(Detail(WeatherDetailSlot.CLOUD_COVER, R.string.weather_detail_cloud_cover, "$it%")) }
        val today = snapshot.daily?.firstOrNull()
        today?.sunshineSeconds?.let { add(Detail(WeatherDetailSlot.UV, R.string.weather_detail_sunshine, formatDuration(context, it))) }
        today?.daylightSeconds?.let { add(Detail(WeatherDetailSlot.UV, R.string.weather_detail_daylight, formatDuration(context, it))) }
        uvProtectionWindow(snapshot, System.currentTimeMillis())?.let { (start, end) ->
            add(Detail(WeatherDetailSlot.UV, R.string.uv_protection, "${formatHour(context, start)}–${formatHour(context, end)}"))
        }
        extras?.snowDepthCm?.takeIf { it >= 1 }?.let { add(Detail(WeatherDetailSlot.PRECIPITATION, R.string.weather_detail_snow_depth, "${it.roundToInt()} cm")) }
        extras?.freezingLevelM?.takeIf { it < 3000 }?.let { add(Detail(WeatherDetailSlot.DEW_POINT, R.string.weather_detail_freezing_level, "${it.roundToInt()} m")) }
        snapshot.hourly.firstOrNull()?.let { stormRisk(it.cape, it.lightningPotential) }?.takeIf { it != StormRisk.LOW }?.let {
            add(Detail(WeatherDetailSlot.RAIN_CHANCE, R.string.weather_detail_storm_risk, context.getString(stormRiskLabel(it))))
        }
    }
    Column(modifier) {
        Surface(color = palette.card, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.rainSurface("details").fillMaxWidth()) {
            Column(Modifier.padding(vertical = 12.dp, horizontal = 8.dp)) {
                details.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { DetailTile(it, palette, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetailTile(detail: Detail, palette: WeatherPalette, modifier: Modifier) {
    Row(
        modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        WeatherDetailIcon(detail.slot, palette.accent, Modifier.size(26.dp))
        Column {
            Text(stringResource(detail.label), color = palette.onBaseMuted, style = MaterialTheme.typography.labelMedium)
            Text(detail.value, color = palette.onBase, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}

@Composable
private fun SunSection(snapshot: WeatherSnapshot, palette: WeatherPalette, modifier: Modifier) {
    val rise = snapshot.extras?.sunriseMillis
    val set = snapshot.extras?.sunsetMillis
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val phase = snapshot.moonPhaseAt(now)
    Column(modifier) {
        RoundedCardContainer(modifier = Modifier.rainSurface("sun"), spacing = 2.dp, cornerRadius = 28.dp) {
            if (rise != null && set != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    SunTile(R.string.weather_detail_sunrise, formatTime(context, rise), palette, Modifier.weight(1f))
                    SunTile(R.string.weather_detail_sunset, formatTime(context, set), palette, Modifier.weight(1f))
                }
            }
            val location = remember(snapshot.updatedAt) { WeatherRepository.lastFetchLocation() }
            val solar = remember(location, now / (60 * 60_000L)) {
                location?.let { SolarTimes.forDay(now, it.latitude, it.longitude) }
            }
            if (solar != null && (solar.eveningGolden != null || solar.eveningBlue != null)) {
                fun range(window: SolarTimes.Window?) = window?.let { "${formatTime(context, it.startMillis)} – ${formatTime(context, it.endMillis)}" }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    range(solar.eveningGolden)?.let { SunTile(R.string.golden_hour, it, palette, Modifier.weight(1f), range(solar.morningGolden)) }
                    range(solar.eveningBlue)?.let { SunTile(R.string.blue_hour, it, palette, Modifier.weight(1f), range(solar.morningBlue)) }
                }
            }
            MoonTile(phase, palette, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SkyEventsSection(snapshot: WeatherSnapshot, palette: WeatherPalette, modifier: Modifier) {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val location = remember(snapshot.updatedAt) { WeatherRepository.lastFetchLocation() }
    val auroraKp by produceState(emptyList<Pair<Long, Double>>(), location) {
        if (location == null || abs(location.latitude) < AURORA_MIN_LATITUDE) return@produceState
        value = try {
            AuroraForecast.kpForecast()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
    val events = remember(snapshot, location, auroraKp, now / (60 * 60_000L)) {
        SkyEvents.upcoming(context, snapshot, location?.latitude, auroraKp, now)
    }
    if (events.isEmpty()) return
    RoundedCardContainer(modifier = modifier.rainSurface("sky_events"), spacing = 2.dp, cornerRadius = 28.dp) {
        events.forEach { SkyEventRow(it, palette, now) }
    }
}

@Composable
private fun SkyEventRow(event: SkyEvent, palette: WeatherPalette, now: Long) {
    val context = LocalContext.current
    val view = LocalView.current
    val title = event.name?.let { stringResource(event.titleRes, it) } ?: stringResource(event.titleRes)
    val past = event.timeMillis < now - 60 * 60_000L
    val day = SimpleDateFormat("EEE d MMM", AppLanguage.locale(AppLanguage.state.value)).format(Date(event.timeMillis))
    val relative = if (abs(event.timeMillis - now) < 60 * 60_000L) {
        stringResource(R.string.sky_now)
    } else {
        DateUtils.getRelativeTimeSpanString(event.timeMillis, now, DateUtils.DAY_IN_MILLIS).toString()
    }
    val detail = listOfNotNull(event.detailRes?.let { context.getString(it) }, event.detail).takeIf { !past }.orEmpty()
    // DateUtils answers "Tomorrow" or "In 3 days" near an event and a full date further out. Adding
    // the formatted day on top of a full date printed the date twice in Arabic, where the relative
    // string already reads as a date.
    val relativeIsDate = relative.any { it.isDigit() }
    val when_ = if (relativeIsDate) relative else "$relative · $day"
    val year = Calendar.getInstance().apply { timeInMillis = event.timeMillis }.get(Calendar.YEAR)
    Surface(color = palette.card, shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (event.searchable) {
                        Modifier.clickable {
                            HapticUtil.performVirtualKeyHaptic(view)
                            val query = Uri.encode("$title $year")
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$query")))
                        }
                    } else {
                        Modifier
                    },
                )
                .graphicsLayer { alpha = if (past) 0.4f else 1f }
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(painterResource(event.kind.iconRes), contentDescription = null, tint = if (past) palette.onBaseMuted else palette.accent, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = palette.onBase,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    (listOf(when_) + detail).joinToString(" · "),
                    color = palette.onBaseMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (event.searchable && !past) {
                Icon(painterResource(R.drawable.rounded_arrow_outward_24), contentDescription = null, tint = palette.onBaseMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private const val AURORA_MIN_LATITUDE = 44.0

@Composable
private fun MoonTile(phase: Double, palette: WeatherPalette, modifier: Modifier) {
    Surface(color = palette.card, shape = MaterialTheme.shapes.extraSmall, modifier = modifier) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Canvas(Modifier.size(40.dp)) {
                drawMoonPhase(center, size.minDimension / 2f, phase, palette.onBase, litAlpha = 0.95f, darkAlpha = 0.18f)
            }
            Column {
                Text(stringResource(R.string.weather_detail_moon), color = palette.onBaseMuted, style = MaterialTheme.typography.labelMedium)
                Text(stringResource(MoonPhase.nameRes(phase)), color = palette.onBase, style = MaterialTheme.typography.headlineSmall)
                Text("${MoonPhase.illuminationPercent(phase)}%", color = palette.onBaseMuted, style = MaterialTheme.typography.bodyMedium)
                val daysToFull = (((0.5 - phase) % 1.0 + 1.0) % 1.0 * MoonPhase.SYNODIC_DAYS).roundToInt()
                Text(
                    if (daysToFull == 0 || daysToFull >= 29) stringResource(R.string.moon_full_tonight) else pluralStringResource(R.plurals.moon_full_in_days, daysToFull, daysToFull),
                    color = palette.onBaseMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun SunTile(label: Int, time: String, palette: WeatherPalette, modifier: Modifier, secondary: String? = null) {
    Surface(color = palette.card, shape = MaterialTheme.shapes.extraSmall, modifier = modifier) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(label), color = palette.onBaseMuted, style = MaterialTheme.typography.labelMedium)
            Text(time, color = palette.onBase, style = if (secondary != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall)
            secondary?.let { Text(it, color = palette.onBaseMuted, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun Footer(
    modifier: Modifier,
    snapshot: WeatherSnapshot,
    error: WeatherError?,
    palette: WeatherPalette,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(snapshot.updatedAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val age = DateUtils.getRelativeTimeSpanString(
        snapshot.updatedAt,
        maxOf(now, snapshot.updatedAt),
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()
    val colors = ButtonDefaults.buttonColors(containerColor = palette.card, contentColor = palette.onBase)
    val height = SplitButtonDefaults.MediumContainerHeight
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SplitButtonLayout(
            modifier = Modifier.weight(1f),
            leadingButton = {
                Surface(
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth().height(height),
                    shape = SplitButtonDefaults.leadingButtonShapesFor(height).shape,
                    color = palette.card,
                    contentColor = palette.onBase,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = error?.let { errorLabel(context, it) } ?: providerLabel(snapshot.providerId),
                                color = palette.accent,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.weather_updated_at, age),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onBaseMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        RefreshIcon(refreshing, palette.accent)
                    }
                }
            },
            trailingButton = {
                SplitButtonDefaults.TrailingButton(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onOpenSettings()
                    },
                    shapes = SplitButtonDefaults.trailingButtonShapesFor(height),
                    colors = colors,
                    contentPadding = SplitButtonDefaults.trailingButtonContentPaddingFor(height),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_settings_24),
                        contentDescription = stringResource(R.string.weather_open_settings),
                        tint = palette.accent,
                        modifier = Modifier.size(SplitButtonDefaults.trailingButtonIconSizeFor(height)),
                    )
                }
            },
        )
        Surface(
            onClick = {
                HapticUtil.performVirtualKeyHaptic(view)
                onShare()
            },
            shape = CircleShape,
            color = palette.card,
            contentColor = palette.accent,
            modifier = Modifier.size(height),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.rounded_share_24), contentDescription = stringResource(R.string.share_action), modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun SettingsButton(palette: WeatherPalette, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val view = LocalView.current
    Button(
        onClick = {
            HapticUtil.performVirtualKeyHaptic(view)
            onClick()
        },
        colors = ButtonDefaults.buttonColors(containerColor = palette.card, contentColor = palette.onBase),
        modifier = modifier.fillMaxWidth(),
    ) {
        Icon(painterResource(R.drawable.rounded_settings_24), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.weather_open_settings))
    }
}

private fun errorLabel(context: Context, error: WeatherError?): String {
    val base = context.getString(
        when (error) {
            WeatherError.MissingApiKey -> R.string.weather_error_missing_key
            WeatherError.InvalidApiKey -> R.string.weather_error_invalid_key
            WeatherError.LocationPermission -> R.string.weather_error_location_permission
            WeatherError.NoLocation -> R.string.weather_error_no_location
            WeatherError.Network -> R.string.weather_error_network
            WeatherError.RateLimited -> R.string.weather_error_rate_limited
            is WeatherError.Unknown, null -> R.string.weather_error_unknown
        },
    )
    val detail = (error as? WeatherError.Unknown)?.message?.takeIf { it.isNotBlank() }
    return if (detail != null) "$base: $detail" else base
}

/**
 * The direction as a word in the UI's own language. The providers report where the wind blows FROM
 * (Open-Meteo wind_direction_10m, AccuWeather Wind.Direction, PirateWeather windBearing), which is
 * the convention every weather service uses and the one a reader expects: 270 degrees is a westerly.
 * The words live in resources so an Arabic screen reads "من الشمال الغربي" rather than a Latin code.
 */
@Composable
internal fun windDirectionWords(degrees: Double): String =
    windDirectionWords(androidx.compose.ui.platform.LocalContext.current, degrees)

internal fun windDirectionWords(context: android.content.Context, degrees: Double): String {
    val names = context.resources.getStringArray(R.array.wind_directions)
    val index = (((degrees % 360 + 360) % 360) / 45.0).roundToInt() % 8
    return context.getString(R.string.wind_from, names[index.coerceIn(0, names.size - 1)])
}

internal fun compass(degrees: Double): String {
    val points = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    return points[(((degrees % 360 + 360) % 360) / 45.0).roundToInt() % 8]
}

internal fun dayName(millis: Long): String =
    SimpleDateFormat("EEE", AppLanguage.locale(AppLanguage.state.value)).format(Date(millis)).latinDigits()

private fun formatTime(context: Context, millis: Long): String {
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    return isolatedTime(SimpleDateFormat(pattern, AppLanguage.locale(AppLanguage.state.value)).format(Date(millis)).latinDigits())
}

/**
 * A time is one left-to-right run: the reading, then the marker after it.
 *
 * In an Arabic paragraph the digit run and the marker are two bidi runs, and the paragraph puts the
 * Arabic marker first, so "11 م" was drawn as "م11". Wrapping the whole thing in a left-to-right
 * isolate keeps the number first and the marker after it, in Arabic and in English alike.
 */
private fun isolatedTime(text: String): String = "\u2066" + text + "\u2069"

internal fun formatHour(context: Context, millis: Long, zone: java.util.TimeZone? = null): String {
    // The space is deliberate: "11م" as one run has no boundary for the isolate to keep, and the
    // marker reads as part of the number.
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h a"
    return isolatedTime(
        SimpleDateFormat(pattern, AppLanguage.locale(AppLanguage.state.value))
            .apply { if (zone != null) timeZone = zone }
            .format(Date(millis))
            .lowercase(Locale.getDefault())
            .latinDigits(),
    )
}

@Composable
private fun RefreshIcon(refreshing: Boolean, tint: Color) {
    if (refreshing) {
        val angle by rememberInfiniteTransition(label = "refreshSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "refreshAngle",
        )
        Icon(painterResource(R.drawable.rounded_refresh_24), null, tint = tint, modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = angle })
    } else {
        Icon(painterResource(R.drawable.rounded_refresh_24), stringResource(R.string.weather_refresh), tint = tint, modifier = Modifier.size(24.dp))
    }
}

private tailrec fun Context.findWindow(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findWindow()
    else -> null
}

private const val AMBIENT_RANGE_DP = 260
private const val AMBIENT_SETTLE_VELOCITY = 1200f

internal fun ambientAvailable(rootPx: Int, clockPx: Int, forecastPx: Int): Int =
    if (rootPx <= 0 || clockPx <= 0) 0 else (rootPx - 2 * maxOf(clockPx, forecastPx)).coerceAtLeast(1)

internal fun ambientForecastFits(rootPx: Int, clockPx: Int, forecastPx: Int): Boolean =
    rootPx <= 0 || ambientAvailable(rootPx, clockPx, forecastPx) >= rootPx / 3

internal fun Modifier.ambientCenter(fraction: Float, fullHeightPx: Int, availablePx: () -> Int = { 0 }): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = lerp(placeable.height.toFloat(), maxOf(fullHeightPx, placeable.height).toFloat(), fraction).roundToInt()
    val available = availablePx()
    val fit = if (available > 0 && placeable.height > available) available.toFloat() / placeable.height else 1f
    val scale = lerp(1f, fit, fraction)
    layout(placeable.width, height) {
        placeable.placeRelativeWithLayer(0, ((height - placeable.height) / 2f * fraction).roundToInt()) {
            scaleX = scale
            scaleY = scale
        }
    }
}

private suspend fun settleAmbient(state: MutableFloatState, target: Float, instant: Boolean) {
    if (instant) {
        state.floatValue = target
        return
    }
    animate(state.floatValue, target, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { value, _ ->
        state.floatValue = value
    }
}

@Composable
internal fun AmbientClock(
    ambient: () -> Float,
    palette: WeatherPalette,
    modifier: Modifier,
    timeMillis: Long? = null,
    showReturn: Boolean = false,
    atNow: Boolean = true,
    onReturn: () -> Unit = {},
) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L)
        }
    }
    val is24Hour = DateFormat.is24HourFormat(context)
    val pattern = if (is24Hour) "HH:mm" else "h:mm"
    val shown = timeMillis ?: now
    val text = remember(shown, pattern) { SimpleDateFormat(pattern, AppLanguage.locale(AppLanguage.state.value)).format(Date(shown)) }
    var previous by remember { mutableLongStateOf(shown) }
    val forward = shown >= previous
    SideEffect { previous = shown }
    // Numbers taken from upstream rather than nudged: its RollingClock sets no letter spacing and no
    // per-character slot, and its digit style carries a line height of 0.86 of the size. Ours had a
    // 0.62 em slot per character and the default line height, which is the spacing that did not match.
    val clockStyle = TextStyle(
        fontFamily = temperatureFont(70, 200),
        fontSize = 40.sp,
        lineHeight = 34.4.sp,
        letterSpacing = 0.sp,
    )
    Column(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .padding(top = AMBIENT_EDGE_GAP)
            .graphicsLayer {
                val reveal = ((ambient() - 0.4f) / 0.6f).coerceIn(0f, 1f)
                alpha = reveal
                translationY = (1f - reveal) * 16.dp.toPx()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (timeMillis != null) {
            val dayLabel = if (atNow) context.getString(R.string.timeline_now) else timelineDayLabel(context, shown, now)
            CounterText(dayLabel, palette.onBaseMuted, MaterialTheme.typography.titleMedium, forward = forward)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
        if (timeMillis != null) {
            Box(Modifier.size(TIMELINE_RETURN_SIZE), contentAlignment = Alignment.Center) {
                val reveal by animateFloatAsState(if (showReturn) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "timelineReturn")
                IconButton(
                    onClick = onReturn,
                    enabled = showReturn,
                    modifier = Modifier.graphicsLayer {
                        alpha = reveal
                        scaleX = 0.6f + 0.4f * reveal
                        scaleY = 0.6f + 0.4f * reveal
                    },
                ) {
                    Icon(painterResource(R.drawable.rounded_history_24), stringResource(R.string.timeline_back_to_now), tint = palette.onBase)
                }
            }
        }
        RollingClock(text, palette.onBase, forward, clockStyle)
        if (timeMillis != null) {
            Box(Modifier.width(TIMELINE_RETURN_SIZE).align(Alignment.Bottom).padding(start = 4.dp, bottom = 8.dp)) {
                if (!is24Hour) {
                    val meridiem = remember(shown) { SimpleDateFormat("a", AppLanguage.locale(AppLanguage.state.value)).format(Date(shown)) }
                    CounterText(meridiem, palette.onBase, TextStyle(fontFamily = temperatureFont(70, 200), fontSize = 16.sp), forward = forward)
                }
            }
        }
        }
    }
}

private fun timelineDayLabel(context: Context, shown: Long, now: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    val days = java.time.temporal.ChronoUnit.DAYS.between(
        java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
        java.time.Instant.ofEpochMilli(shown).atZone(zone).toLocalDate(),
    )
    return when (days) {
        0L -> context.getString(R.string.weather_detail_today)
        1L -> context.getString(R.string.timeline_tomorrow)
        else -> SimpleDateFormat("EEEE", AppLanguage.locale(AppLanguage.state.value)).format(Date(shown))
    }
}

@Composable
internal fun TimelineRain(ambient: () -> Float, chance: Int?, palette: WeatherPalette, modifier: Modifier = Modifier) {
    var last by remember { mutableIntStateOf(chance ?: 0) }
    val shown = chance ?: last
    val forward = shown >= last
    SideEffect { last = shown }
    Row(
        modifier
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .padding(bottom = AMBIENT_EDGE_GAP)
            .graphicsLayer {
                val reveal = ((ambient() - 0.4f) / 0.6f).coerceIn(0f, 1f)
                alpha = if (chance == null) 0f else reveal
                translationY = (1f - reveal) * 16.dp.toPx()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(R.drawable.rounded_rainy_24), null, tint = palette.accent, modifier = Modifier.size(28.dp))
        RollingClock("$shown%", palette.onBase, forward, MaterialTheme.typography.headlineMedium)
    }
}

@Composable
internal fun providerLabel(providerId: String): String {
    val provider = WeatherProviders.byId(providerId)
    return provider.attributionRes?.let { stringResource(it) } ?: provider.displayName
}
