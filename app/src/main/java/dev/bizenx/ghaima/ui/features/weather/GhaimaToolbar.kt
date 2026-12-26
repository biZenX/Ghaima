/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.features.weather

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.ui.components.WeatherIcon
import dev.bizenx.ghaima.utils.HapticUtil
import dev.bizenx.ghaima.weather.WeatherIconStyle
import dev.bizenx.ghaima.weather.model.WeatherCondition

enum class GhaimaTab(val id: String, @StringRes val titleRes: Int) {
    HOME("home", R.string.tab_home),
    CONDITIONS("conditions", R.string.tab_conditions),
    ACTIVITIES("activities", R.string.tab_activities),
    SKY("sky", R.string.tab_sky),
    ;

    companion object {
        fun parseOrder(raw: String?): List<GhaimaTab> {
            if (raw.isNullOrBlank()) return entries.toList()
            val parsed = raw.split(",").mapNotNull { id -> entries.firstOrNull { it.id == id } }
            val missing = entries.filterNot { it in parsed }
            return parsed + missing
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GhaimaBottomToolbar(
    tabs: List<GhaimaTab>,
    selected: GhaimaTab,
    condition: WeatherCondition,
    isDay: Boolean,
    palette: WeatherPalette,
    visible: Boolean,
    onSelect: (GhaimaTab) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenAsk: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 12.dp, start = 16.dp, end = 16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onOpenDrawer()
                },
                shape = CircleShape,
                color = if (palette.isLight) palette.card else Color(0xE618202E),
                shadowElevation = 6.dp,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_location_on_24),
                        contentDescription = stringResource(R.string.drawer_locations_title),
                        tint = palette.onBase,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            HorizontalFloatingToolbar(
                expanded = true,
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                    toolbarContainerColor = if (palette.isLight) palette.card else Color(0xEB161E2C),
                    toolbarContentColor = palette.onBase,
                ),
            ) {
                tabs.forEach { tab ->
                    val active = tab == selected
                    val pillBg = if (active) palette.accent else Color.Transparent
                    val iconTint = if (active) {
                        if (palette.isLight) Color.White else Color.Black
                    } else {
                        palette.onBaseMuted
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .clickable {
                                HapticUtil.performVirtualKeyHaptic(view)
                                onSelect(tab)
                            },
                    ) {
                        TabGlyph(tab = tab, condition = condition, isDay = isDay, tint = iconTint)
                    }
                }
            }

            Surface(
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    onOpenAsk()
                },
                shape = CircleShape,
                color = palette.accent,
                shadowElevation = 6.dp,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_auto_awesome_24),
                        contentDescription = stringResource(R.string.ask_ghaima_title),
                        tint = if (palette.isLight) Color.White else Color.Black,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TabGlyph(
    tab: GhaimaTab,
    condition: WeatherCondition,
    isDay: Boolean,
    tint: Color,
) {
    val iconMod = Modifier.size(22.dp)
    val label = stringResource(tab.titleRes)
    when (tab) {
        GhaimaTab.HOME -> WeatherIcon(condition, isDay, tint, iconMod, style = WeatherIconStyle.FILLED)
        GhaimaTab.CONDITIONS -> Box(
            iconMod
                .padding(1.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(tint),
        )
        GhaimaTab.ACTIVITIES -> Icon(painterResource(R.drawable.rounded_directions_run_24), label, iconMod, tint)
        GhaimaTab.SKY -> Icon(painterResource(R.drawable.rounded_bedtime_24), label, iconMod, tint)
    }
}
