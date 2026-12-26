/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 *
 * Feature Module: UI Feature - Weather
 * File: WeatherSettingsUI.kt
 * Description: Weather source, display and debug settings.
 */

package dev.bizenx.ghaima.ui.features.weather

import android.app.WallpaperManager
import android.content.ComponentName
import dev.bizenx.ghaima.weather.wallpaper.GhaimaWallpaperService
import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import dev.bizenx.ghaima.weather.notify.WeatherNotifications
import java.util.Calendar
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.DisposableEffect
import android.provider.Settings
import android.view.ViewTreeObserver
import dev.bizenx.ghaima.weather.location.DeviceLocationSource
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import dev.bizenx.ghaima.ui.theme.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.utils.latinDigits
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.ui.components.menus.SegmentedDropdownMenuItem
import dev.bizenx.ghaima.ui.core.cards.ConfigPickerItem
import dev.bizenx.ghaima.ui.core.cards.IconToggleItem
import dev.bizenx.ghaima.ui.core.containers.RoundedCardContainer
import dev.bizenx.ghaima.ui.core.sheets.GhaimaBottomSheet
import dev.bizenx.ghaima.utils.AppIconManager
import dev.bizenx.ghaima.utils.AppIconMode
import dev.bizenx.ghaima.utils.CompatibilityFeature
import dev.bizenx.ghaima.utils.HapticUtil
import dev.bizenx.ghaima.weather.DistanceUnit
import dev.bizenx.ghaima.weather.PrecipitationUnit
import dev.bizenx.ghaima.weather.PressureUnit
import dev.bizenx.ghaima.weather.TemperatureUnit
import dev.bizenx.ghaima.weather.WeatherIconStyle
import dev.bizenx.ghaima.weather.WeatherRepository
import dev.bizenx.ghaima.weather.WeatherUnits
import dev.bizenx.ghaima.weather.WindSpeedUnit
import dev.bizenx.ghaima.weather.aqi.AqiProviders
import dev.bizenx.ghaima.weather.radar.RadarException
import dev.bizenx.ghaima.weather.radar.RadarProviders
import dev.bizenx.ghaima.weather.radar.RadarRepository
import dev.bizenx.ghaima.weather.radar.RadarStatus
import dev.bizenx.ghaima.weather.model.WeatherError
import dev.bizenx.ghaima.weather.provider.OpenMeteoModels
import dev.bizenx.ghaima.weather.provider.WeatherProviders
import dev.bizenx.ghaima.weather.work.WeatherScheduler
import kotlinx.coroutines.launch


private val REFRESH_OPTIONS = listOf(30, 60, 120, 180, 360)

private val COMPATIBILITY_OPTIONS = listOf(
    Triple(CompatibilityFeature.STILL_EFFECTS, R.drawable.rounded_rainy_24, R.string.compat_still_effects),
    Triple(CompatibilityFeature.NO_BLUR, R.drawable.rounded_blur_on_24, R.string.compat_no_blur),
    Triple(CompatibilityFeature.NO_GLASS, R.drawable.rounded_water_drop_24, R.string.compat_no_glass),
    Triple(CompatibilityFeature.NO_HEAT_HAZE, R.drawable.rounded_thermostat_24, R.string.compat_no_heat_haze),
    Triple(CompatibilityFeature.REDUCED_MOTION, R.drawable.rounded_animation_24, R.string.compat_reduced_motion),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WeatherSettingsUI(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val settings = remember { SettingsRepository(context) }
    var providerId by remember { mutableStateOf(WeatherProviders.resolve(settings.getWeatherProvider(), settings.getWeatherApiKey("weatherapi")).id) }
    val provider = WeatherProviders.byId(providerId)
    val weatherState by WeatherRepository.state.collectAsState()

    var compatibility by remember { mutableStateOf(settings.isCompatibilityMode()) }
    var ambientForecast by remember { mutableStateOf(settings.isAmbientForecastEnabled()) }
    var ambientTimeline by remember { mutableStateOf(settings.isAmbientTimelineEnabled()) }
    var screensaverAutoAnimate by remember { mutableStateOf(settings.isScreensaverAutoAnimateEnabled()) }
    var unitsExpanded by remember { mutableStateOf(false) }
    var showCompatibilityInfo by remember { mutableStateOf(false) }
    var showLocations by remember { mutableStateOf(false) }
    var showPreciseInfo by remember { mutableStateOf(false) }
    var showSections by remember { mutableStateOf(false) }
    var effects by remember { mutableStateOf(settings.isWeatherEffectsEnabled()) }
    var locationScene by remember { mutableStateOf(settings.isLocationSceneEnabled()) }
    var weatherHaptics by remember { mutableStateOf(settings.isWeatherHapticsEnabled()) }
    var refreshMinutes by remember { mutableIntStateOf(settings.getWeatherRefreshMinutes()) }
    var savedKey by remember { mutableStateOf(settings.getWeatherApiKey(providerId).orEmpty()) }
    var keyInput by remember { mutableStateOf(savedKey) }
    var keyVisible by remember { mutableStateOf(false) }

    fun refreshNow() {
        scope.launch { WeatherRepository.refresh(context, force = true) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
            SectionTitle(R.string.settings_language_title)
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                val language by AppLanguage.state.collectAsState()
                listOf(
                    AppLanguage.ARABIC to R.string.settings_language_arabic,
                    AppLanguage.ENGLISH to R.string.settings_language_english,
                ).forEach { (tag, label) ->
                    IconToggleItem(
                        iconRes = R.drawable.rounded_globe_24,
                        title = stringResource(label),
                        showToggle = false,
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            AppLanguage.set(context, tag)
                        },
                        trailingContent = {
                            if (language == tag) {
                                Icon(
                                    painter = painterResource(R.drawable.rounded_check_24),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                    )
                }
            }

            SectionTitle(R.string.weather_section_source)
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                var locationTick by remember { mutableIntStateOf(0) }
                val locationLabel = remember(locationTick) {
                    settings.getWeatherManualLocation()?.third?.takeIf { settings.getWeatherLocationMode() == "manual" }
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_location_on_24,
                    title = stringResource(R.string.weather_choose_location),
                    showToggle = false,
                    onClick = { showLocations = true },
                    trailingContent = {
                        Text(
                            text = locationLabel ?: stringResource(R.string.weather_location_device),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
                var precise by remember { mutableStateOf(DeviceLocationSource.hasPrecisePermission(context)) }
                var askedPrecise by remember { mutableStateOf(false) }
                DisposableEffect(view) {
                    val listener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
                        if (focused) precise = DeviceLocationSource.hasPrecisePermission(context)
                    }
                    view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
                    onDispose { view.viewTreeObserver.removeOnWindowFocusChangeListener(listener) }
                }
                val preciseLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
                    val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
                    precise = granted
                    if (granted) refreshNow()
                    if (!granted && askedPrecise) openAppSettings(context)
                    askedPrecise = true
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_my_location_24,
                    title = stringResource(R.string.precise_location_title),
                    showToggle = false,
                    onInfoClick = { showPreciseInfo = true },
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        if (precise) {
                            openAppSettings(context)
                        } else {
                            preciseLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }
                    },
                    trailingContent = {
                        Text(
                            text = stringResource(if (precise) R.string.precise_location_on else R.string.precise_location_off),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
                if (showLocations) {
                    LocationPickerSheet(
                        scope = scope,
                        onDismissRequest = {
                            showLocations = false
                            locationTick++
                        },
                    )
                }
                var advancedSourcesExpanded by remember { mutableStateOf(false) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_tune_24,
                    title = stringResource(R.string.settings_advanced_title),
                    description = stringResource(R.string.settings_advanced_subtitle),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        advancedSourcesExpanded = !advancedSourcesExpanded
                    },
                    trailingContent = {
                        Icon(
                            painter = painterResource(
                                if (advancedSourcesExpanded) R.drawable.rounded_keyboard_arrow_up_24 else R.drawable.rounded_keyboard_arrow_down_24,
                            ),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
                AnimatedVisibility(visible = advancedSourcesExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ConfigPickerItem(
                    title = stringResource(R.string.weather_provider_title),
                    selectedValue = localizedWeatherProviderName(provider.id, provider.displayName),
                    iconRes = R.drawable.rounded_cloud_24,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    WeatherProviders.all.forEach { option ->
                        SegmentedDropdownMenuItem(
                            text = { Text(localizedWeatherProviderName(option.id, option.displayName)) },
                            onClick = {
                                if (option.id != providerId) {
                                    settings.setWeatherProvider(option.id)
                                    WeatherScheduler.schedule(context, settings.getWeatherRefreshMinutes())
                                    providerId = option.id
                                    savedKey = settings.getWeatherApiKey(option.id).orEmpty()
                                    keyInput = savedKey
                                    scope.launch {
                                        WeatherRepository.clear(context)
                                        WeatherRepository.refresh(context, force = true)
                                    }
                                }
                            },
                        )
                    }
                }
                if (provider.id == "openmeteo") {
                    var modelId by remember { mutableStateOf(settings.getWeatherOpenMeteoModel()) }
                    val modelLabel: @Composable (OpenMeteoModels.Model) -> String = { model ->
                        model.labelRes?.let { stringResource(it) } ?: model.label
                    }
                    ConfigPickerItem(
                        title = stringResource(R.string.weather_model_title),
                        selectedValue = modelLabel(OpenMeteoModels.all.firstOrNull { it.id == modelId } ?: OpenMeteoModels.all.first()),
                        iconRes = R.drawable.rounded_model_training_24,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OpenMeteoModels.all.forEach { option ->
                            SegmentedDropdownMenuItem(
                                text = { Text(modelLabel(option)) },
                                onClick = {
                                    if (option.id != modelId) {
                                        settings.setWeatherOpenMeteoModel(option.id)
                                        modelId = option.id
                                        scope.launch {
                                            WeatherRepository.clear(context)
                                            WeatherRepository.refresh(context, force = true)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
                if (provider.requiresApiKey) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceBright,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = keyInput,
                                onValueChange = { keyInput = it.trim() },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text(stringResource(R.string.weather_api_key_title)) },
                                leadingIcon = { Icon(painterResource(R.drawable.rounded_key_24), contentDescription = null) },
                                trailingIcon = {
                                    Row {
                                        IconButton(onClick = {
                                            HapticUtil.performVirtualKeyHaptic(view)
                                            clipboardText(context)?.let { keyInput = it.trim() }
                                        }) {
                                            Icon(painterResource(R.drawable.rounded_content_paste_24), contentDescription = stringResource(R.string.shorten_paste_button))
                                        }
                                        IconButton(onClick = {
                                            HapticUtil.performVirtualKeyHaptic(view)
                                            keyVisible = !keyVisible
                                        }) {
                                            Icon(
                                                painterResource(if (keyVisible) R.drawable.rounded_visibility_off_24 else R.drawable.rounded_visibility_24),
                                                contentDescription = null,
                                            )
                                        }
                                    }
                                },
                                visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    autoCorrectEnabled = false,
                                    imeAction = ImeAction.Done,
                                ),
                                shape = RoundedCornerShape(16.dp),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                provider.signupUrl?.let { url ->
                                    TextButton(onClick = {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        openUrl(context, url)
                                    }) {
                                        Text(stringResource(R.string.weather_get_api_key))
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Button(
                                    onClick = {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        settings.setWeatherApiKey(providerId, keyInput)
                                        savedKey = keyInput
                                        refreshNow()
                                    },
                                    enabled = keyInput != savedKey,
                                ) {
                                    Text(stringResource(R.string.action_save))
                                }
                            }
                        }
                    }
                }
                var aqiProviderId by remember { mutableStateOf(AqiProviders.resolve(settings.getAqiProvider())) }
                val offLabel = stringResource(R.string.widget_forecast_off)
                ConfigPickerItem(
                    title = stringResource(R.string.aqi_provider_title),
                    selectedValue = localizedAqiProviderName(aqiProviderId, offLabel),
                    iconRes = R.drawable.rounded_air_24,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AqiProviders.all.forEach { (id, _) ->
                        SegmentedDropdownMenuItem(
                            text = { Text(localizedAqiProviderName(id, offLabel)) },
                            onClick = {
                                aqiProviderId = id
                                settings.setAqiProvider(id)
                            },
                        )
                    }
                }
                var radarProviderId by remember { mutableStateOf(RadarProviders.resolve(settings.getRadarProvider())) }
                ConfigPickerItem(
                    title = stringResource(R.string.radar_provider_title),
                    selectedValue = localizedRadarProviderName(radarProviderId, offLabel),
                    iconRes = R.drawable.rounded_radar_24,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    RadarProviders.all.forEach { (id, _) ->
                        SegmentedDropdownMenuItem(
                            text = { Text(localizedRadarProviderName(id, offLabel)) },
                            onClick = {
                                radarProviderId = id
                                settings.setRadarProvider(id)
                                RadarRepository.clearStatus()
                                if (id != RadarProviders.OFF_ID) {
                                    scope.launch {
                                        try {
                                            RadarRepository.current(context)
                                        } catch (_: RadarException) {
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
                val radarStatus by RadarRepository.status.collectAsState()
                LaunchedEffect(Unit) {
                    if (radarProviderId != RadarProviders.OFF_ID && radarStatus == null) {
                        try {
                            RadarRepository.current(context)
                        } catch (_: RadarException) {
                        }
                    }
                }
                AnimatedVisibility(visible = radarProviderId != RadarProviders.OFF_ID && radarStatus is RadarStatus.Failed) {
                    val shownStatus = remember { mutableStateOf(radarStatus) }
                    if (radarStatus is RadarStatus.Failed) shownStatus.value = radarStatus
                    val failed = shownStatus.value as? RadarStatus.Failed
                    val container = if (failed != null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                    val content = if (failed != null) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                    Surface(color = container, shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                painterResource(if (failed != null) R.drawable.rounded_warning_24 else R.drawable.rounded_check_24),
                                contentDescription = null,
                                tint = content,
                            )
                            Text(
                                text = failed?.let { radarErrorText(context, it.error) }.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = content,
                            )
                        }
                    }
                }
                    }
                }
                ConfigPickerItem(
                    title = stringResource(R.string.weather_refresh_interval_title),
                    selectedValue = intervalLabel(context, refreshMinutes),
                    iconRes = R.drawable.rounded_schedule_24,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    REFRESH_OPTIONS.forEach { minutes ->
                        SegmentedDropdownMenuItem(
                            text = { Text(intervalLabel(context, minutes)) },
                            onClick = {
                                refreshMinutes = minutes
                                settings.setWeatherRefreshMinutes(minutes)
                                WeatherScheduler.schedule(context, minutes)
                            },
                        )
                    }
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_straighten_24,
                    title = stringResource(R.string.weather_section_units),
                    showToggle = false,
                    onClick = { unitsExpanded = !unitsExpanded },
                    trailingContent = {
                        Icon(
                            painter = painterResource(if (unitsExpanded) R.drawable.rounded_keyboard_arrow_up_24 else R.drawable.rounded_keyboard_arrow_down_24),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
                AnimatedVisibility(visible = unitsExpanded) {
                    val unitsCountry = remember { settings.deviceCountryIso() }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        UnitPickerItem(
                            title = R.string.weather_units_temperature,
                            options = TemperatureUnit.entries,
                            iconRes = R.drawable.rounded_thermostat_24,
                            id = { it.id },
                            symbol = { it.symbol },
                            system = WeatherUnits.systemTemperature(unitsCountry),
                            scientific = WeatherUnits.scientificTemperature(),
                            stored = settings.getWeatherUnits(),
                            onSelected = settings::setWeatherUnits,
                        )
                        ConfigPickerItem(
                            title = stringResource(R.string.weather_units_decimals),
                            selectedValue = decimalsLabel(context, settings.getTemperatureDecimals()),
                            iconRes = R.drawable.rounded_straighten_24,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            listOf(0, 1, 2).forEach { places ->
                                SegmentedDropdownMenuItem(
                                    text = { Text(decimalsLabel(context, places)) },
                                    onClick = { settings.setTemperatureDecimals(places) },
                                )
                            }
                        }
                        UnitPickerItem(
                            title = R.string.weather_units_wind,
                            options = WindSpeedUnit.entries,
                            iconRes = R.drawable.rounded_air_24,
                            id = { it.id },
                            symbol = { it.symbol },
                            system = WeatherUnits.systemWind(unitsCountry),
                            scientific = WeatherUnits.scientificWind(),
                            stored = settings.getWindUnit(),
                            onSelected = settings::setWindUnit,
                        )
                        UnitPickerItem(
                            title = R.string.weather_units_pressure,
                            options = PressureUnit.entries,
                            iconRes = R.drawable.rounded_compress_24,
                            id = { it.id },
                            symbol = { it.symbol },
                            system = WeatherUnits.systemPressure(unitsCountry),
                            scientific = WeatherUnits.scientificPressure(),
                            stored = settings.getPressureUnit(),
                            onSelected = settings::setPressureUnit,
                        )
                        UnitPickerItem(
                            title = R.string.weather_units_distance,
                            options = DistanceUnit.entries,
                            iconRes = R.drawable.rounded_visibility_24,
                            id = { it.id },
                            symbol = { it.symbol },
                            system = WeatherUnits.systemDistance(unitsCountry),
                            scientific = WeatherUnits.scientificDistance(),
                            stored = settings.getDistanceUnit(),
                            onSelected = settings::setDistanceUnit,
                        )
                        UnitPickerItem(
                            title = R.string.weather_units_precipitation,
                            options = PrecipitationUnit.entries,
                            iconRes = R.drawable.rounded_water_drop_24,
                            id = { it.id },
                            symbol = { it.symbol },
                            system = WeatherUnits.systemPrecipitation(unitsCountry),
                            scientific = WeatherUnits.scientificPrecipitation(),
                            stored = settings.getPrecipitationUnit(),
                            onSelected = settings::setPrecipitationUnit,
                        )
                    }
                }
                val sourceError = weatherState.error?.takeIf { it !is WeatherError.LocationPermission && it !is WeatherError.NoLocation }
                AnimatedVisibility(visible = sourceError != null) {
                    val shownError = remember { mutableStateOf(sourceError) }
                    if (sourceError != null) shownError.value = sourceError
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.rounded_warning_24),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = shownError.value?.let { errorText(context, it) }.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            SectionTitle(R.string.weather_section_display)
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                var iconStyle by remember { mutableStateOf(WeatherIconStyle.fromId(settings.getWeatherIconStyle())) }
                Surface(color = MaterialTheme.colorScheme.surfaceBright, shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.fillMaxWidth()) {
                    WeatherIconStyleCarousel(
                        selected = iconStyle,
                        onSelected = {
                            iconStyle = it
                            settings.setWeatherIconStyle(it.id)
                        },
                    )
                }
                var appIconMode by remember { mutableStateOf(AppIconMode.fromId(settings.getAppIconMode())) }
                Surface(color = MaterialTheme.colorScheme.surfaceBright, shape = MaterialTheme.shapes.extraSmall, modifier = Modifier.fillMaxWidth()) {
                    AppIconPickerCard(
                        selected = appIconMode,
                        onSelected = { mode ->
                            appIconMode = mode
                            settings.setAppIconMode(mode.id)
                            AppIconManager.applyMode(context, mode, weatherState.snapshot)
                            WeatherScheduler.schedule(context, settings.getWeatherRefreshMinutes())
                        },
                    )
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_visibility_24,
                    title = stringResource(R.string.what_to_show_title),
                    showToggle = false,
                    onClick = { showSections = true },
                )
                var themeMode by remember { mutableStateOf(settings.getThemeMode()) }
                ConfigPickerItem(
                    title = stringResource(R.string.theme_mode_title),
                    selectedValue = when (themeMode) {
                        "light" -> stringResource(R.string.theme_mode_light)
                        "system" -> stringResource(R.string.theme_mode_system)
                        else -> stringResource(R.string.theme_mode_dark)
                    },
                    iconRes = R.drawable.rounded_tune_24,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(
                        "dark" to R.string.theme_mode_dark,
                        "light" to R.string.theme_mode_light,
                        "system" to R.string.theme_mode_system,
                    ).forEach { (id, labelRes) ->
                        SegmentedDropdownMenuItem(
                            text = { Text(stringResource(labelRes)) },
                            onClick = {
                                themeMode = id
                                settings.setThemeMode(id)
                            },
                        )
                    }
                }
                var solidCards by remember { mutableStateOf(settings.isSolidCardsEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_dashboard_24,
                    title = stringResource(R.string.solid_cards_title),
                    isChecked = solidCards,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        solidCards = it
                        settings.setSolidCardsEnabled(it)
                    },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    var dynamicAccent by remember { mutableStateOf(settings.isDynamicWallpaperAccentEnabled()) }
                    IconToggleItem(
                        iconRes = R.drawable.rounded_auto_awesome_24,
                        title = stringResource(R.string.dynamic_wallpaper_accent_title),
                        isChecked = dynamicAccent,
                        onCheckedChange = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            dynamicAccent = it
                            settings.setDynamicWallpaperAccentEnabled(it)
                        },
                    )
                }
                var useSystemFont by remember { mutableStateOf(settings.isUseSystemFontEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_straighten_24,
                    title = stringResource(R.string.system_font_title),
                    isChecked = useSystemFont,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        useSystemFont = it
                        settings.setUseSystemFontEnabled(it)
                    },
                )
                val iconPackLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) {
                        val count = dev.bizenx.ghaima.weather.CustomIconPackManager.importZip(context, uri)
                        val msg = if (count > 0) {
                            context.getString(R.string.custom_icon_pack_imported, count)
                        } else {
                            context.getString(R.string.custom_icon_pack_empty)
                        }
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_apps_24,
                    title = stringResource(R.string.custom_icon_pack_title),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        iconPackLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    },
                )
                var gadgetbridge by remember { mutableStateOf(settings.isGadgetbridgeEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_globe_24,
                    title = stringResource(R.string.gadgetbridge_api_title),
                    isChecked = gadgetbridge,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        gadgetbridge = it
                        settings.setGadgetbridgeEnabled(it)
                    },
                )
                var shapedDetails by remember { mutableStateOf(settings.isShapedDetailsEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_dashboard_24,
                    title = stringResource(R.string.shaped_details_title),
                    isChecked = shapedDetails,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        shapedDetails = it
                        settings.setShapedDetailsEnabled(it)
                    },
                )
                var showTabOrder by remember { mutableStateOf(false) }
                if (showTabOrder) {
                    TabOrderSheet(settings = settings, onDismiss = { showTabOrder = false })
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_tune_24,
                    title = stringResource(R.string.tab_order_title),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        showTabOrder = true
                    },
                )
                var shakeToRefresh by remember { mutableStateOf(settings.isShakeToRefreshEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_vibration_24,
                    title = stringResource(R.string.shake_to_refresh_title),
                    isChecked = shakeToRefresh,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        shakeToRefresh = it
                        settings.setShakeToRefreshEnabled(it)
                    },
                )
                var immersiveNav by remember { mutableStateOf(settings.isImmersiveNavEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_visibility_24,
                    title = stringResource(R.string.immersive_nav_title),
                    isChecked = immersiveNav,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        immersiveNav = it
                        settings.setImmersiveNavEnabled(it)
                    },
                )
                var searchEngine by remember { mutableStateOf(dev.bizenx.ghaima.utils.SearchEngine.fromId(settings.getSearchEngine())) }
                ConfigPickerItem(
                    title = stringResource(R.string.search_engine_title),
                    selectedValue = searchEngine.label,
                    iconRes = R.drawable.rounded_globe_24,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    dev.bizenx.ghaima.utils.SearchEngine.entries.forEach { engine ->
                        SegmentedDropdownMenuItem(
                            text = { Text(engine.label) },
                            onClick = {
                                searchEngine = engine
                                settings.setSearchEngine(engine.id)
                            },
                        )
                    }
                }
                val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                    if (uri != null) {
                        val ok = dev.bizenx.ghaima.data.repository.SettingsBackup.exportToUri(context, uri)
                        android.widget.Toast.makeText(
                            context,
                            if (ok) R.string.backup_export_done else R.string.backup_export_failed,
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
                val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) {
                        val count = dev.bizenx.ghaima.data.repository.SettingsBackup.importFromUri(context, uri)
                        val msg = if (count > 0) context.getString(R.string.backup_import_done, count) else context.getString(R.string.backup_import_failed)
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_history_24,
                    title = stringResource(R.string.backup_export_title),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        exportLauncher.launch("ghaima-settings.json")
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_refresh_24,
                    title = stringResource(R.string.backup_import_title),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        importLauncher.launch(arrayOf("application/json", "text/plain"))
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_rainy_24,
                    title = stringResource(R.string.weather_effects_title),
                    isChecked = effects,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        effects = it
                        settings.setWeatherEffectsEnabled(it)
                    },
                )
                var showSceneGlobe by remember { mutableStateOf(false) }
                if (showSceneGlobe) {
                    SceneGlobeSheet(onDismiss = { showSceneGlobe = false })
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_landscape_24,
                    title = stringResource(R.string.location_visualization_title),
                    isChecked = locationScene,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        locationScene = it
                        settings.setLocationSceneEnabled(it)
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_globe_24,
                    title = stringResource(R.string.scene_globe_title),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        showSceneGlobe = true
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_vibration_24,
                    title = stringResource(R.string.weather_haptics_title),
                    isChecked = weatherHaptics,
                    enabled = effects,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        weatherHaptics = it
                        settings.setWeatherHapticsEnabled(it)
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_speed_24,
                    title = stringResource(R.string.compatibility_mode_title),
                    onInfoClick = { showCompatibilityInfo = true },
                    isChecked = compatibility,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        compatibility = it
                        settings.setCompatibilityMode(it)
                    },
                )
                AnimatedVisibility(visible = compatibility) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        COMPATIBILITY_OPTIONS.forEach { (feature, iconRes, titleRes) ->
                            var checked by remember { mutableStateOf(settings.isCompatibilityFeatureEnabled(feature)) }
                            IconToggleItem(
                                iconRes = iconRes,
                                title = stringResource(titleRes),
                                isChecked = checked,
                                onCheckedChange = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    checked = it
                                    settings.setCompatibilityFeatureEnabled(feature, it)
                                },
                            )
                        }
                    }
                }
            }

            SectionTitle(R.string.notify_section)
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                var summary by remember { mutableStateOf(settings.isMorningSummaryEnabled() && WeatherNotifications.canPost(context)) }
                var summaryHour by remember { mutableIntStateOf(settings.getMorningSummaryHour()) }
                var rainAlerts by remember { mutableStateOf(settings.isRainAlertEnabled() && WeatherNotifications.canPost(context)) }
                var heatwaveAlerts by remember { mutableStateOf(settings.isHeatwaveAlertEnabled() && WeatherNotifications.canPost(context)) }
                var dustAlerts by remember { mutableStateOf(settings.isDustAlertEnabled() && WeatherNotifications.canPost(context)) }
                var skyAlerts by remember { mutableStateOf(settings.isSkyAlertEnabled() && WeatherNotifications.canPost(context)) }
                var pendingToggle by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
                val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    pendingToggle?.invoke(granted)
                    pendingToggle = null
                }
                fun withPermission(apply: (Boolean) -> Unit) {
                    if (WeatherNotifications.canPost(context) || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        apply(true)
                    } else {
                        pendingToggle = apply
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_notifications_24,
                    title = stringResource(R.string.notify_morning_summary),
                    isChecked = summary,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        val apply: (Boolean) -> Unit = { allowed ->
                            summary = checked && allowed
                            settings.setMorningSummaryEnabled(summary)
                            WeatherNotifications.scheduleSummary(context)
                        }
                        if (checked) withPermission(apply) else apply(true)
                    },
                )
                AnimatedVisibility(visible = summary) {
                    ConfigPickerItem(
                        title = stringResource(R.string.notify_summary_time),
                        selectedValue = hourLabel(context, summaryHour),
                        iconRes = R.drawable.rounded_schedule_24,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        (5..11).forEach { hour ->
                            SegmentedDropdownMenuItem(
                                text = { Text(hourLabel(context, hour)) },
                                onClick = {
                                    summaryHour = hour
                                    settings.setMorningSummaryHour(hour)
                                    WeatherNotifications.scheduleSummary(context)
                                },
                            )
                        }
                    }
                }
                IconToggleItem(
                    iconRes = R.drawable.rounded_rainy_24,
                    title = stringResource(R.string.notify_rain_alert),
                    isChecked = rainAlerts,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        val apply: (Boolean) -> Unit = { allowed ->
                            rainAlerts = checked && allowed
                            settings.setRainAlertEnabled(rainAlerts)
                        }
                        if (checked) withPermission(apply) else apply(true)
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_warning_24,
                    title = stringResource(R.string.notify_heatwave_alert),
                    isChecked = heatwaveAlerts,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        val apply: (Boolean) -> Unit = { allowed ->
                            heatwaveAlerts = checked && allowed
                            settings.setHeatwaveAlertEnabled(heatwaveAlerts)
                        }
                        if (checked) withPermission(apply) else apply(true)
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_air_24,
                    title = stringResource(R.string.notify_dust_alert),
                    isChecked = dustAlerts,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        val apply: (Boolean) -> Unit = { allowed ->
                            dustAlerts = checked && allowed
                            settings.setDustAlertEnabled(dustAlerts)
                        }
                        if (checked) withPermission(apply) else apply(true)
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_auto_awesome_24,
                    title = stringResource(R.string.notify_sky_alert),
                    isChecked = skyAlerts,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        val apply: (Boolean) -> Unit = { allowed ->
                            skyAlerts = checked && allowed
                            settings.setSkyAlertEnabled(skyAlerts)
                        }
                        if (checked) withPermission(apply) else apply(true)
                    },
                )
                var eveningSummary by remember { mutableStateOf(settings.isEveningSummaryEnabled() && WeatherNotifications.canPost(context)) }
                var eveningHour by remember { mutableIntStateOf(settings.getEveningSummaryHour()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_notifications_24,
                    title = stringResource(R.string.notify_evening_summary),
                    isChecked = eveningSummary,
                    onCheckedChange = { checked ->
                        HapticUtil.performVirtualKeyHaptic(view)
                        val apply: (Boolean) -> Unit = { allowed ->
                            eveningSummary = checked && allowed
                            settings.setEveningSummaryEnabled(eveningSummary)
                            WeatherNotifications.scheduleEveningSummary(context)
                        }
                        if (checked) withPermission(apply) else apply(true)
                    },
                )
                AnimatedVisibility(visible = eveningSummary) {
                    ConfigPickerItem(
                        title = stringResource(R.string.notify_evening_time),
                        selectedValue = hourLabel(context, eveningHour),
                        iconRes = R.drawable.rounded_schedule_24,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        (16..23).forEach { hour ->
                            SegmentedDropdownMenuItem(
                                text = { Text(hourLabel(context, hour)) },
                                onClick = {
                                    eveningHour = hour
                                    settings.setEveningSummaryHour(hour)
                                    WeatherNotifications.scheduleEveningSummary(context)
                                },
                            )
                        }
                    }
                }
                var highTempAlert by remember { mutableIntStateOf(settings.getCustomAlertHighTempC()) }
                ConfigPickerItem(
                    title = stringResource(R.string.notify_custom_high_temp_setting),
                    selectedValue = if (highTempAlert > 0) "${highTempAlert}°C" else stringResource(R.string.sim_alert_off),
                    iconRes = R.drawable.rounded_thermostat_24,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(0, 30, 35, 38, 42).forEach { c ->
                        SegmentedDropdownMenuItem(
                            text = { Text(if (c > 0) "${c}°C" else stringResource(R.string.sim_alert_off)) },
                            onClick = {
                                highTempAlert = c
                                settings.setCustomAlertHighTempC(c)
                            },
                        )
                    }
                }
                var windAlert by remember { mutableIntStateOf(settings.getCustomAlertWindKph()) }
                ConfigPickerItem(
                    title = stringResource(R.string.notify_custom_wind_setting),
                    selectedValue = if (windAlert > 0) "$windAlert km/h" else stringResource(R.string.sim_alert_off),
                    iconRes = R.drawable.rounded_air_24,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(0, 35, 50, 70).forEach { kph ->
                        SegmentedDropdownMenuItem(
                            text = { Text(if (kph > 0) "$kph km/h" else stringResource(R.string.sim_alert_off)) },
                            onClick = {
                                windAlert = kph
                                settings.setCustomAlertWindKph(kph)
                            },
                        )
                    }
                }
            }

            SectionTitle(R.string.settings_widgets_title)
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_apps_24,
                    title = stringResource(R.string.settings_widgets_pin_button),
                    description = stringResource(R.string.settings_widgets_subtitle),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        val manager = android.appwidget.AppWidgetManager.getInstance(context)
                        val providerComponent = ComponentName(context, dev.bizenx.ghaima.weather.widget.WeatherWidgetReceiver::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
                            manager.requestPinAppWidget(providerComponent, null, null)
                        } else {
                            android.widget.Toast.makeText(context, R.string.settings_widgets_pin_unsupported, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }

            SectionTitle(R.string.weather_section_screensaver)
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                IconToggleItem(
                    iconRes = R.drawable.rounded_landscape_24,
                    title = stringResource(R.string.wallpaper_set),
                    showToggle = false,
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        val preview = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                            .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, GhaimaWallpaperService::class.java))
                        runCatching { context.startActivity(preview) }
                            .onFailure { runCatching { context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) } }
                    },
                )
                var wallpaperEffects by remember { mutableStateOf(settings.isWallpaperEffectsEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_rainy_24,
                    title = stringResource(R.string.wallpaper_effects),
                    isChecked = wallpaperEffects,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        wallpaperEffects = it
                        settings.setWallpaperEffectsEnabled(it)
                    },
                )
                var wallpaperSmooth by remember { mutableStateOf(settings.isWallpaperSmoothEnabled()) }
                IconToggleItem(
                    iconRes = R.drawable.rounded_speed_24,
                    title = stringResource(R.string.wallpaper_smooth),
                    isChecked = wallpaperSmooth,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        wallpaperSmooth = it
                        settings.setWallpaperSmoothEnabled(it)
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_dashboard_24,
                    title = stringResource(R.string.screensaver_show_forecast),
                    isChecked = ambientForecast,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        ambientForecast = it
                        settings.setAmbientForecastEnabled(it)
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_schedule_24,
                    title = stringResource(R.string.timeline_mode),
                    isChecked = ambientTimeline,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        ambientTimeline = it
                        settings.setAmbientTimelineEnabled(it)
                    },
                )
                IconToggleItem(
                    iconRes = R.drawable.rounded_schedule_24,
                    title = stringResource(R.string.screensaver_auto_animate),
                    isChecked = screensaverAutoAnimate,
                    onCheckedChange = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        screensaverAutoAnimate = it
                        settings.setScreensaverAutoAnimateEnabled(it)
                    },
                )
            }
    }

    if (showCompatibilityInfo) {
        CompatibilityInfoSheet(onDismiss = { showCompatibilityInfo = false })
    }
    if (showPreciseInfo) {
        InfoSheet(R.string.precise_location_title, R.string.precise_location_info, onDismiss = { showPreciseInfo = false })
    }
    if (showSections) {
        SectionsSheet(settings, onDismiss = { showSections = false })
    }
}

@Composable
private fun TabOrderSheet(settings: SettingsRepository, onDismiss: () -> Unit) {
    val view = LocalView.current
    var order by remember { mutableStateOf(GhaimaTab.parseOrder(settings.getTabOrder())) }
    GhaimaBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.tab_order_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                order.forEachIndexed { index, tab ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceBright,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(tab.titleRes),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    if (index > 0) {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        val next = order.toMutableList()
                                        val item = next.removeAt(index)
                                        next.add(index - 1, item)
                                        order = next
                                        settings.setTabOrder(next.joinToString(",") { it.id })
                                    }
                                },
                                enabled = index > 0,
                            ) {
                                Icon(painterResource(R.drawable.rounded_keyboard_arrow_up_24), contentDescription = null)
                            }
                            IconButton(
                                onClick = {
                                    if (index < order.lastIndex) {
                                        HapticUtil.performVirtualKeyHaptic(view)
                                        val next = order.toMutableList()
                                        val item = next.removeAt(index)
                                        next.add(index + 1, item)
                                        order = next
                                        settings.setTabOrder(next.joinToString(",") { it.id })
                                    }
                                },
                                enabled = index < order.lastIndex,
                            ) {
                                Icon(painterResource(R.drawable.rounded_keyboard_arrow_down_24), contentDescription = null)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
private fun SectionsSheet(settings: SettingsRepository, onDismiss: () -> Unit) {
    val view = LocalView.current
    var order by remember { mutableStateOf(settings.getMainSectionOrder()) }
    GhaimaBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.what_to_show_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            RoundedCardContainer(spacing = 2.dp, cornerRadius = 24.dp) {
                order.forEachIndexed { index, section ->
                    var visible by remember(section) { mutableStateOf(settings.isMainSectionVisible(section)) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            IconToggleItem(
                                iconRes = section.iconRes,
                                title = stringResource(section.titleRes),
                                isChecked = visible,
                                onCheckedChange = {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    visible = it
                                    settings.setMainSectionVisible(section, it)
                                },
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    val mutable = order.toMutableList()
                                    val item = mutable.removeAt(index)
                                    mutable.add(index - 1, item)
                                    order = mutable
                                    settings.setMainSectionOrder(mutable)
                                }
                            },
                            enabled = index > 0,
                        ) {
                            Icon(painterResource(R.drawable.rounded_keyboard_arrow_up_24), contentDescription = null)
                        }
                        IconButton(
                            onClick = {
                                if (index < order.lastIndex) {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    val mutable = order.toMutableList()
                                    val item = mutable.removeAt(index)
                                    mutable.add(index + 1, item)
                                    order = mutable
                                    settings.setMainSectionOrder(mutable)
                                }
                            },
                            enabled = index < order.lastIndex,
                        ) {
                            Icon(painterResource(R.drawable.rounded_keyboard_arrow_down_24), contentDescription = null)
                        }
                    }
                }
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

@Composable
private fun CompatibilityInfoSheet(onDismiss: () -> Unit) = InfoSheet(R.string.compatibility_mode_title, R.string.compatibility_info, onDismiss)

@Composable
private fun InfoSheet(titleRes: Int, bodyRes: Int, onDismiss: () -> Unit) {
    GhaimaBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
internal fun SectionTitle(res: Int) {
    Text(
        text = stringResource(res),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp),
    )
}

private fun radarErrorText(context: Context, error: RadarException): String = context.getString(
    when (error.reason) {
        RadarException.Reason.NO_LOCATION -> R.string.radar_error_no_location
        RadarException.Reason.MISSING_KEY -> R.string.radar_error_missing_key
        RadarException.Reason.INVALID_KEY -> R.string.radar_error_invalid_key
        RadarException.Reason.RATE_LIMITED -> R.string.radar_error_rate_limited
        RadarException.Reason.NETWORK -> R.string.radar_error_network
        RadarException.Reason.BAD_RESPONSE -> R.string.radar_error_unknown
    },
)

private fun hourLabel(context: Context, hour: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, 0)
    }
    return java.text.SimpleDateFormat("h:mm a", AppLanguage.locale(AppLanguage.state.value))
        .format(time.time)
        .latinDigits()
}

private fun decimalsLabel(context: Context, places: Int): String = when (places) {
    0 -> context.getString(R.string.weather_decimals_none)
    2 -> context.getString(R.string.weather_decimals_two)
    else -> context.getString(R.string.weather_decimals_one)
}

private fun intervalLabel(context: Context, minutes: Int): String =
    if (minutes < 60) {
        context.getString(R.string.weather_interval_minutes, minutes)
    } else {
        context.getString(R.string.weather_interval_hours, minutes / 60)
    }

private fun errorText(context: Context, error: WeatherError): String {
    val base = context.getString(
        when (error) {
            WeatherError.MissingApiKey -> R.string.weather_error_missing_key
            WeatherError.InvalidApiKey -> R.string.weather_error_invalid_key
            WeatherError.LocationPermission -> R.string.weather_error_location_permission
            WeatherError.NoLocation -> R.string.weather_error_no_location
            WeatherError.Network -> R.string.weather_error_network
            WeatherError.RateLimited -> R.string.weather_error_rate_limited
            is WeatherError.Unknown -> R.string.weather_error_unknown
        },
    )
    val detail = (error as? WeatherError.Unknown)?.message?.takeIf { it.isNotBlank() }
    return if (detail != null) "$base: $detail" else base
}

internal fun clipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    return clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}

internal fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

@Composable
private fun <T> UnitPickerItem(
    title: Int,
    options: List<T>,
    iconRes: Int,
    id: (T) -> String,
    symbol: (T) -> String,
    system: T,
    scientific: T,
    stored: String,
    onSelected: (String) -> Unit,
) {
    var selected by remember { mutableStateOf(stored) }
    val systemLabel = stringResource(R.string.weather_units_system)
    val scientificLabel = stringResource(R.string.weather_units_scientific)
    // Show the unit that is actually in force. The app default is the scientific preset, and it
    // used to be drawn as "System (°F)": the row named a preset it was not on, and the symbols it
    // printed were the device's, not the ones the numbers were using.
    val active = when (selected) {
        SettingsRepository.WEATHER_UNITS_SYSTEM -> "$systemLabel (${symbol(system)})"
        SettingsRepository.WEATHER_UNITS_SCIENTIFIC -> "$scientificLabel (${symbol(scientific)})"
        else -> options.firstOrNull { id(it) == selected }?.let(symbol) ?: "$scientificLabel (${symbol(scientific)})"
    }
    ConfigPickerItem(
        title = stringResource(title),
        selectedValue = active,
        iconRes = iconRes,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SegmentedDropdownMenuItem(
            text = { Text("$systemLabel (${symbol(system)})") },
            onClick = {
                selected = SettingsRepository.WEATHER_UNITS_SYSTEM
                onSelected(SettingsRepository.WEATHER_UNITS_SYSTEM)
            },
        )
        SegmentedDropdownMenuItem(
            text = { Text("$scientificLabel (${symbol(scientific)})") },
            onClick = {
                selected = SettingsRepository.WEATHER_UNITS_SCIENTIFIC
                onSelected(SettingsRepository.WEATHER_UNITS_SCIENTIFIC)
            },
        )
        options.forEach { option ->
            SegmentedDropdownMenuItem(
                text = { Text(symbol(option)) },
                onClick = {
                    selected = id(option)
                    onSelected(id(option))
                },
            )
        }
    }
}

@Composable
private fun localizedWeatherProviderName(id: String, fallback: String): String = when (id) {
    "openmeteo" -> stringResource(R.string.provider_openmeteo)
    "metnorway" -> stringResource(R.string.provider_metnorway)
    "nws" -> stringResource(R.string.provider_nws)
    "pirateweather" -> stringResource(R.string.provider_pirateweather)
    "tomorrowio" -> stringResource(R.string.provider_tomorrowio)
    "visualcrossing" -> stringResource(R.string.provider_visualcrossing)
    "openweathermap" -> stringResource(R.string.provider_openweathermap)
    "weatherapi" -> stringResource(R.string.provider_weatherapi)
    "accuweather" -> stringResource(R.string.provider_accuweather)
    "yandex" -> stringResource(R.string.provider_yandex)
    else -> fallback
}

@Composable
private fun localizedAqiProviderName(id: String, offLabel: String): String = when (id) {
    AqiProviders.OPEN_METEO_ID -> stringResource(R.string.provider_openmeteo)
    else -> offLabel
}

@Composable
private fun localizedRadarProviderName(id: String, offLabel: String): String = when (id) {
    RadarProviders.RAINVIEWER_ID -> stringResource(R.string.provider_radar_rainviewer)
    RadarProviders.OPENWEATHERMAP_ID -> stringResource(R.string.provider_openweathermap)
    else -> offLabel
}

@Composable
private fun AppIconPickerCard(
    selected: AppIconMode,
    onSelected: (AppIconMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val weatherSnapshot by WeatherRepository.state.collectAsState()
    val autoPreview = remember(weatherSnapshot.snapshot) {
        AppIconManager.resolveVariant(weatherSnapshot.snapshot).previewRes
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.app_icon_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppIconMode.entries.forEach { mode ->
                val isSelected = mode == selected
                val previewRes = mode.fixedVariant?.previewRes ?: autoPreview
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            HapticUtil.performVirtualKeyHaptic(view)
                            onSelected(mode)
                        }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = if (isSelected) 2.5.dp else 0.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceBright,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .padding(if (isSelected) 3.dp else 0.dp),
                    ) {
                        Image(
                            painter = painterResource(previewRes),
                            contentDescription = stringResource(mode.labelRes),
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(13.dp)),
                        )
                    }
                    Text(
                        text = stringResource(mode.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
