package dev.bizenx.ghaima.ui.components

import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import dev.bizenx.ghaima.weather.CustomIconPackManager
import dev.bizenx.ghaima.weather.WeatherDetailSlot
import dev.bizenx.ghaima.weather.WeatherIconSlot
import dev.bizenx.ghaima.weather.WeatherIconStyle
import dev.bizenx.ghaima.weather.detailIcon
import dev.bizenx.ghaima.weather.model.WeatherCondition

val LocalWeatherIconStyle = staticCompositionLocalOf { WeatherIconStyle.Default }

@Composable
fun WeatherIcon(
    condition: WeatherCondition,
    isDay: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    style: WeatherIconStyle = LocalWeatherIconStyle.current,
) = WeatherIcon(WeatherIconSlot.of(condition, isDay), tint, modifier, style)

@Composable
fun WeatherIcon(
    slot: WeatherIconSlot,
    tint: Color,
    modifier: Modifier = Modifier,
    style: WeatherIconStyle = LocalWeatherIconStyle.current,
) {
    val context = LocalContext.current
    val customBitmap = remember(slot, style) {
        if (CustomIconPackManager.hasCustomPack(context)) CustomIconPackManager.bitmapFor(context, slot) else null
    }
    if (customBitmap != null) {
        Image(customBitmap.asImageBitmap(), contentDescription = null, modifier = modifier)
        return
    }
    val painter = painterResource(style.icon(slot))
    if (style.tintable) {
        Icon(painter, contentDescription = null, tint = tint, modifier = modifier)
    } else {
        Image(painter, contentDescription = null, modifier = modifier)
    }
}

@Composable
fun WeatherDetailIcon(
    slot: WeatherDetailSlot,
    tint: Color,
    modifier: Modifier = Modifier,
    style: WeatherIconStyle = LocalWeatherIconStyle.current,
) {
    val painter = painterResource(style.detailIcon(slot))
    if (style.tintable) {
        Icon(painter, contentDescription = null, tint = tint, modifier = modifier)
    } else {
        Image(painter, contentDescription = null, modifier = modifier)
    }
}
