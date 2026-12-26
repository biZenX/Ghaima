/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.features.weather

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.ui.theme.Text
import dev.bizenx.ghaima.utils.HapticUtil
import dev.bizenx.ghaima.weather.location.WeatherPlace
import dev.bizenx.ghaima.weather.location.WeatherPlaces

@Composable
internal fun LocationsDrawerSheet(
    currentName: String?,
    palette: WeatherPalette,
    onUseDeviceLocation: () -> Unit,
    onSelectPlace: (WeatherPlace) -> Unit,
    onManageLocations: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings = remember(context) { SettingsRepository(context) }
    val savedPlaces = remember(currentName) { WeatherPlaces(context).saved() }
    val isDeviceMode = settings.getWeatherLocationMode() != "manual"

    ModalDrawerSheet(
        drawerContainerColor = if (palette.isLight) palette.base else Color(0xFF101622),
        drawerContentColor = palette.onBase,
        modifier = Modifier.width(304.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.drawer_locations_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.onBase,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )

            // Current GPS location tile
            DrawerLocationRow(
                title = stringResource(R.string.weather_location_device),
                subtitle = if (isDeviceMode) currentName else null,
                iconRes = R.drawable.rounded_my_location_24,
                selected = isDeviceMode,
                palette = palette,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onUseDeviceLocation()
                    onClose()
                },
            )

            if (savedPlaces.isNotEmpty()) {
                HorizontalDivider(color = palette.onBase.copy(alpha = 0.10f), modifier = Modifier.padding(vertical = 4.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    savedPlaces.forEach { place ->
                        val selected = !isDeviceMode && currentName == place.name
                        DrawerLocationRow(
                            title = place.name,
                            subtitle = null,
                            iconRes = R.drawable.rounded_location_on_24,
                            selected = selected,
                            palette = palette,
                            onClick = {
                                HapticUtil.performVirtualKeyHaptic(view)
                                onSelectPlace(place)
                                onClose()
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            HorizontalDivider(color = palette.onBase.copy(alpha = 0.10f))

            DrawerActionRow(
                iconRes = R.drawable.rounded_location_city_24,
                label = stringResource(R.string.weather_choose_location),
                palette = palette,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onClose()
                    onManageLocations()
                },
            )
            DrawerActionRow(
                iconRes = R.drawable.rounded_settings_24,
                label = stringResource(R.string.settings_activity_label),
                palette = palette,
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onClose()
                    onOpenSettings()
                },
            )
        }
    }
}

@Composable
private fun DrawerLocationRow(
    title: String,
    subtitle: String?,
    iconRes: Int,
    selected: Boolean,
    palette: WeatherPalette,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (selected) palette.accent.copy(alpha = 0.22f) else palette.card,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (selected) palette.accent else palette.onBaseMuted,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = palette.onBase,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onBaseMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.rounded_check_24),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DrawerActionRow(
    iconRes: Int,
    label: String,
    palette: WeatherPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = palette.onBaseMuted,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = palette.onBase,
        )
    }
}
