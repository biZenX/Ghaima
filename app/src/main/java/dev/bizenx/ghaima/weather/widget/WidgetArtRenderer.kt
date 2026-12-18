package dev.bizenx.ghaima.weather.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.ui.features.weather.dayName
import dev.bizenx.ghaima.ui.features.weather.displayCondition
import dev.bizenx.ghaima.ui.features.weather.formatHour
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.model.WeatherCondition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

internal object WidgetArtRenderer {

    private fun latinFont(context: Context): Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.google_sans_flex) }.getOrNull()
            ?: Typeface.create("sans-serif-light", Typeface.NORMAL)

    private fun arabicRegular(context: Context): Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) }.getOrNull()
            ?: Typeface.SANS_SERIF

    private fun arabicBold(context: Context): Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD

    private fun uiFont(context: Context, bold: Boolean = false): Typeface {
        val isArabic = AppLanguage.locale(AppLanguage.state.value).language == "ar"
        return if (isArabic) {
            if (bold) arabicBold(context) else arabicRegular(context)
        } else {
            val base = latinFont(context)
            if (bold) Typeface.create(base, Typeface.BOLD) else base
        }
    }

    /**
     * High-Density OLED Halftone Dot-Matrix widget (matches Image 10):
     * - 34-column dense halftone dot cloud with crisp directional lighting
     * - Bundled google_sans_flex + ibm_plex_sans_arabic fonts
     */
    fun renderDotMatrix(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((180 * density).toInt())
        val h = heightPx.coerceAtLeast((180 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val clip = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawColor(Color.BLACK)

        val pad = min(w, h) * 0.085f
        val snapshot = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val isArabic = AppLanguage.locale(AppLanguage.state.value).language == "ar"
        val digitsFace = latinFont(context)
        val textFace = uiFont(context, bold = false)
        val textBold = uiFont(context, bold = true)

        // Top-left: Temperature in google_sans_flex
        val tempText = snapshot?.let { WeatherFormat.temperature(it.tempC, weather.units.temperature, 0) } ?: "--°"
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (min(w, h) * 0.195f).coerceIn(24f * density, 56f * density)
            typeface = digitsFace
        }
        val topBaseline = pad - tempPaint.fontMetrics.ascent
        canvas.drawText(tempText, pad, topBaseline, tempPaint)

        // Top-right: 2-line rain summary
        val (line1, line2) = buildTwoLineSummary(localized, snapshot, isArabic)
        val summarySize = (min(w, h) * 0.066f).coerceIn(10f * density, 16f * density)
        val summaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = summarySize
            typeface = textFace
            textAlign = Paint.Align.RIGHT
        }
        val summaryBold = TextPaint(summaryPaint).apply {
            color = Color.WHITE
            typeface = textBold
        }
        val summaryX = w - pad
        val summaryY1 = pad + summarySize * 1.15f
        val summaryY2 = summaryY1 + summarySize * 1.38f
        canvas.drawText(line1, summaryX, summaryY1, summaryPaint)
        canvas.drawText(line2, summaryX, summaryY2, summaryBold)

        // Center: High-density 34-column halftone dot-matrix cloud
        val artTop = topBaseline + pad * 0.30f
        val artBottom = h - pad - min(w, h) * 0.23f
        val artRect = RectF(pad * 0.9f, artTop, w - pad * 0.9f, artBottom.coerceAtLeast(artTop + 24f))
        drawHighDensityHalftoneCloud(canvas, artRect, snapshot?.condition ?: WeatherCondition.CLOUDY, density)

        // Bottom: 4 hourly forecast columns with subtle vertical hairlines
        val hours = snapshot?.upcomingHours(weather.now)?.take(4).orEmpty()
        val rowBottom = h - pad * 0.92f
        val timeSize = (min(w, h) * 0.058f).coerceIn(9f * density, 14f * density)
        val hourTempSize = (min(w, h) * 0.092f).coerceIn(12f * density, 22f * density)
        val rowTop = rowBottom - timeSize - hourTempSize - 6f * density
        val cols = 4
        val colW = (w - pad * 2f) / cols

        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = timeSize
            typeface = textFace
        }
        val colTempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = hourTempSize
            typeface = digitsFace
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(48, 255, 255, 255)
            strokeWidth = 1f * density
        }

        for (i in 0 until cols) {
            val x = pad + i * colW + (if (i > 0) 5f * density else 0f)
            val fadeAlpha = if (i == cols - 1) 125 else 245
            if (i > 0) {
                val divX = pad + i * colW - colW * 0.05f
                canvas.drawLine(divX, rowTop + 2f * density, divX, rowBottom, dividerPaint)
            }
            val item = hours.getOrNull(i)
            val hLabel = item?.let { formatHour(localized, it.timeMillis) } ?: "--"
            val tLabel = item?.let { hItem -> weather?.let { WeatherFormat.temperature(hItem.tempC, it.units.temperature, 0) } } ?: "--°"
            timePaint.color = Color.argb((fadeAlpha * 0.65f).toInt(), 255, 255, 255)
            colTempPaint.color = Color.argb(fadeAlpha, 255, 255, 255)
            canvas.drawText(hLabel, x, rowTop + timeSize, timePaint)
            canvas.drawText(tLabel, x, rowBottom, colTempPaint)
        }

        val edgeFade = Paint().apply {
            shader = LinearGradient(w - pad * 2.2f, rowTop, w.toFloat(), rowTop, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(w - pad * 2.2f, rowTop - 4f, w.toFloat(), h.toFloat(), edgeFade)

        drawRim(canvas, w, h, cornerPx, density, Color.argb(32, 255, 255, 255))
        canvas.restore()
        return bitmap
    }

    /**
     * Minimalist OLED ASCII Weather widget with custom bundled fonts & guaranteed non-overlapping city/temp.
     */
    fun renderAsciiOled(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((140 * density).toInt())
        val h = heightPx.coerceAtLeast((140 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val clip = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawColor(Color.BLACK)

        val pad = min(w, h) * 0.10f
        val snapshot = weather?.snapshot
        val lines = asciiLinesFor(snapshot?.condition ?: WeatherCondition.RAIN, snapshot?.isDay ?: true)

        val asciiSize = (min(w, h) * 0.088f).coerceIn(11f * density, 26f * density)
        val asciiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = asciiSize
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val lineHeight = asciiSize * 1.24f
        val centerY = (h - pad * 1.5f) * 0.48f
        var y = centerY - (lines.size * lineHeight) / 2f + asciiSize
        lines.forEach { line ->
            canvas.drawText(line, w / 2f, y, asciiPaint)
            y += lineHeight
        }

        val bottomSize = (min(w, h) * 0.112f).coerceIn(13f * density, 22f * density)
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = bottomSize
            typeface = uiFont(context, bold = false)
            textAlign = Paint.Align.LEFT
        }
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = bottomSize * 1.05f
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val cityRaw = snapshot?.locationName ?: AppLanguage.localized(context).getString(R.string.app_name)
        val temp = snapshot?.let { WeatherFormat.temperature(it.tempC, weather.units.temperature, 0) } ?: "--°"
        val tempWidth = tempPaint.measureText(temp)
        val maxCityWidth = (w - pad * 2f - tempWidth - 14f * density).coerceAtLeast(32f * density)
        val city = TextUtils.ellipsize(cityRaw, cityPaint, maxCityWidth, TextUtils.TruncateAt.END).toString()
        val bottomY = h - pad
        canvas.drawText(city, pad, bottomY, cityPaint)
        canvas.drawText(temp, w - pad, bottomY, tempPaint)

        drawRim(canvas, w, h, cornerPx, density, Color.argb(32, 255, 255, 255))
        canvas.restore()
        return bitmap
    }

    /**
     * Iconic City Landmark Split Widget (matches Image 6 — London Big Ben / Cairo Tower / Kaaba):
     * - Right side: crystal-clear city landmark photo fetched dynamically from Wikipedia
     * - Left side: frosted atmospheric gradient with City, huge Temp, Condition, Wind, Humidity, Visibility
     */
    fun renderLandmarkCard(
        context: Context,
        weather: WidgetWeather?,
        landmark: Bitmap?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((200 * density).toInt())
        val h = heightPx.coerceAtLeast((200 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val clip = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)

        if (landmark != null) {
            // Smart landmark framing: preserves tower tops (top-biased crop) and places the monument
            // on the sharp right side while keeping the softer sky/background behind the blurred left panel.
            val framed = frameLandmarkForRightSide(landmark, w, h)
            canvas.drawBitmap(framed, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            drawBlurredLeftHalf(canvas, framed, w, h)
            framed.recycle()
        } else {
            val fallback = Paint().apply {
                shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.parseColor("#4B6682"), Color.parseColor("#1D2D42"), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), fallback)
        }

        // Subtle frosted legibility scrim on the blurred left half (preserves bright sky tones while keeping white text crisp)
        val leftVeil = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w * 0.62f, 0f,
                intArrayOf(Color.argb(92, 18, 26, 36), Color.argb(64, 22, 30, 42), Color.argb(0, 22, 30, 42)),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), leftVeil)

        val snapshot = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val pad = min(w, h) * 0.088f
        val leftMaxW = w * 0.52f

        // 1. Top-left Location Pin vector icon + Governorate name
        val pinSize = (min(w, h) * 0.056f).coerceIn(10f * density, 15f * density)
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(245, 255, 255, 255)
            textSize = (min(w, h) * 0.056f).coerceIn(10f * density, 14.5f * density)
            typeface = uiFont(context, bold = true)
            setShadowLayer(2f * density, 0f, 1f * density, Color.argb(120, 0, 0, 0))
        }
        val pinCy = pad + cityPaint.textSize * 0.55f
        drawPinIcon(canvas, pad + pinSize * 0.45f, pinCy, pinSize)
        val govTitle = snapshot?.let { LandmarkPhotoRepository.displayGovernorate(context, it.region, it.locationName) }
            ?.takeIf { it.isNotBlank() }
        val rawCity = (govTitle ?: snapshot?.locationName ?: localized.getString(R.string.app_name)).uppercase(Locale.getDefault())
        val cityX = pad + pinSize * 1.15f
        val city = TextUtils.ellipsize(rawCity, cityPaint, (leftMaxW - pinSize * 1.15f).coerceAtLeast(32f * density), TextUtils.TruncateAt.END).toString()
        canvas.drawText(city, cityX, pad + cityPaint.textSize, cityPaint)

        // 2. Hero Temperature (tall, crisp, bold — matches London reference)
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (min(w, h) * 0.28f).coerceIn(34f * density, 76f * density)
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            letterSpacing = -0.03f
            setShadowLayer(4f * density, 0f, 2f * density, Color.argb(100, 0, 0, 0))
        }
        val tempStr = snapshot?.let { WeatherFormat.temperature(it.tempC, weather.units.temperature, 0) } ?: "--°"
        val tempY = pad + cityPaint.textSize + tempPaint.textSize * 1.04f
        canvas.drawText(tempStr, pad, tempY, tempPaint)

        // 3. Weather Icon + Vertical Divider + Condition label
        val condRowY = tempY + min(w, h) * 0.135f
        val iconR = (min(w, h) * 0.055f).coerceIn(9f * density, 16f * density)
        drawMiniWeatherGlyph(canvas, pad + iconR * 1.15f, condRowY - iconR * 0.25f, iconR, snapshot?.condition ?: WeatherCondition.PARTLY_CLOUDY, snapshot?.isDay ?: true)
        val divX = pad + iconR * 2.75f
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 255, 255, 255)
            strokeWidth = 1f * density
        }
        canvas.drawLine(divX, condRowY - iconR * 0.95f, divX, condRowY + iconR * 0.55f, divPaint)

        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(242, 255, 255, 255)
            textSize = (min(w, h) * 0.052f).coerceIn(9.5f * density, 13.5f * density)
            typeface = uiFont(context, bold = true)
            setShadowLayer(2f * density, 0f, 1f * density, Color.argb(110, 0, 0, 0))
        }
        val cond = snapshot?.let { displayCondition(localized, it.condition, it.conditionText) } ?: ""
        val condX = divX + 7f * density
        val condEllip = TextUtils.ellipsize(cond.uppercase(Locale.getDefault()), condPaint, (leftMaxW - (condX - pad)).coerceAtLeast(32f * density), TextUtils.TruncateAt.END).toString()
        canvas.drawText(condEllip, condX, condRowY + condPaint.textSize * 0.18f, condPaint)

        // 4. Bottom-left telemetry stack with clean vector icons (Wind, Humidity, Visibility)
        val statPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(242, 255, 255, 255)
            textSize = (min(w, h) * 0.052f).coerceIn(9.5f * density, 13.5f * density)
            typeface = latinFont(context)
            setShadowLayer(2f * density, 0f, 1f * density, Color.argb(120, 0, 0, 0))
        }
        val statIconR = statPaint.textSize * 0.52f
        val statTextX = pad + statIconR * 2.8f
        val lineGap = statPaint.textSize * 1.85f
        val windStr = snapshot?.let { WeatherFormat.wind(it.windKph, weather.units.wind).uppercase(Locale.ROOT) } ?: "--"
        val humStr = snapshot?.humidity?.let { "$it %" } ?: "--"
        val visStr = snapshot?.extras?.visibilityKm?.let { WeatherFormat.distance(it, weather.units.distance).uppercase(Locale.ROOT) } ?: "--"
        val baseStatsY = h - pad * 1.05f

        drawEyeIcon(canvas, pad + statIconR, baseStatsY - statPaint.textSize * 0.34f, statIconR, density)
        canvas.drawText(visStr, statTextX, baseStatsY, statPaint)

        val humY = baseStatsY - lineGap
        drawHumidityIcon(canvas, pad + statIconR, humY - statPaint.textSize * 0.34f, statIconR, density)
        canvas.drawText(humStr, statTextX, humY, statPaint)

        val windY = baseStatsY - lineGap * 2f
        drawWindIcon(canvas, pad + statIconR, windY - statPaint.textSize * 0.34f, statIconR, density)
        canvas.drawText(windStr, statTextX, windY, statPaint)

        drawRim(canvas, w, h, cornerPx, density, Color.argb(55, 255, 255, 255))
        canvas.restore()
        return bitmap
    }

    /**
     * Bento Split Forecast Dashboard (matches Image 5 — Amsterdam style):
     * - Top sky-blue rounded card: Big Temp + City + H/L + 6 hourly columns
     * - Bottom dark charcoal rounded card: 4 daily forecast rows with Low & High temps
     */
    fun renderBentoDashboard(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((220 * density).toInt())
        val h = heightPx.coerceAtLeast((220 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val clip = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawColor(Color.BLACK)

        val snapshot = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val isDay = snapshot?.isDay ?: true
        val outerPad = 8f * density
        val innerCorner = (cornerPx - outerPad * 0.6f).coerceAtLeast(14f * density)
        val splitY = h * 0.53f

        // Top Bento Card (sky-blue in day, deep slate-blue at night)
        val topRect = RectF(outerPad, outerPad, w - outerPad, splitY - outerPad * 0.5f)
        val topBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDay) Color.parseColor("#A9C1D1") else Color.parseColor("#1D2C42")
        }
        canvas.drawRoundRect(topRect, innerCorner, innerCorner, topBg)

        val topInk = if (isDay) Color.parseColor("#10141A") else Color.WHITE
        val topMuted = if (isDay) Color.argb(180, 16, 20, 26) else Color.argb(185, 255, 255, 255)
        val innerPad = 14f * density

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = topInk
            textSize = (topRect.height() * 0.34f).coerceIn(26f * density, 54f * density)
            typeface = latinFont(context)
        }
        val tempStr = snapshot?.let { WeatherFormat.temperature(it.tempC, weather.units.temperature, 0) } ?: "--°"
        val tempBaseY = topRect.top + innerPad - tempPaint.fontMetrics.ascent * 0.88f
        canvas.drawText(tempStr, topRect.left + innerPad, tempBaseY, tempPaint)

        // City + H/L to the right of temperature
        val infoX = topRect.left + innerPad + tempPaint.measureText(tempStr) + 14f * density
        val infoMaxW = (topRect.right - innerPad - infoX).coerceAtLeast(40f * density)
        val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = topInk
            textSize = (topRect.height() * 0.125f).coerceIn(11f * density, 18f * density)
            typeface = uiFont(context, bold = true)
        }
        val hlPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = topMuted
            textSize = (topRect.height() * 0.10f).coerceIn(9.5f * density, 14f * density)
            typeface = latinFont(context)
        }
        val cityStr = TextUtils.ellipsize(snapshot?.locationName ?: localized.getString(R.string.app_name), cityPaint, infoMaxW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(cityStr, infoX, topRect.top + innerPad + cityPaint.textSize, cityPaint)
        val hlStr = snapshot?.let {
            "H: ${WeatherFormat.temperature(it.todayHighC(), weather.units.temperature, 0)}  L: ${WeatherFormat.temperature(it.todayLowC(), weather.units.temperature, 0)}"
        } ?: ""
        canvas.drawText(hlStr, infoX, topRect.top + innerPad + cityPaint.textSize + hlPaint.textSize * 1.45f, hlPaint)

        // 6 hourly columns at bottom of top card
        val hours = snapshot?.upcomingHours(weather.now)?.take(6).orEmpty()
        val hCount = 6
        val hColW = (topRect.width() - innerPad * 2f) / hCount
        val hTimePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = topMuted
            textSize = (topRect.height() * 0.095f).coerceIn(9f * density, 13f * density)
            typeface = latinFont(context)
            textAlign = Paint.Align.CENTER
        }
        val hTempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = topInk
            textSize = (topRect.height() * 0.115f).coerceIn(10f * density, 16f * density)
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val hBottomY = topRect.bottom - innerPad * 0.8f
        val tempUnit = weather?.units?.temperature
        for (i in 0 until hCount) {
            val cx = topRect.left + innerPad + i * hColW + hColW * 0.5f
            val item = hours.getOrNull(i)
            val label = item?.let { formatHour(localized, it.timeMillis).replace(" ", "") } ?: "--"
            val tVal = if (item != null && tempUnit != null) WeatherFormat.temperature(item.tempC, tempUnit, 0) else "--°"
            canvas.drawText(label, cx, hBottomY - hTempPaint.textSize * 1.45f, hTimePaint)
            canvas.drawText(tVal, cx, hBottomY, hTempPaint)
        }

        // Bottom Bento Card (charcoal 4-day list)
        val botRect = RectF(outerPad, splitY + outerPad * 0.5f, w - outerPad, h - outerPad)
        val botBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#18191C") }
        canvas.drawRoundRect(botRect, innerCorner, innerCorner, botBg)

        val days = snapshot?.daily?.take(4).orEmpty()
        val rowCount = 4
        val rowH = (botRect.height() - innerPad * 1.6f) / rowCount
        val dayPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (rowH * 0.48f).coerceIn(10f * density, 16f * density)
            typeface = uiFont(context, bold = false)
        }
        val lowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(135, 255, 255, 255)
            textSize = dayPaint.textSize
            typeface = latinFont(context)
            textAlign = Paint.Align.RIGHT
        }
        val highPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = dayPaint.textSize
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        for (i in 0 until rowCount) {
            val item = days.getOrNull(i) ?: continue
            val u = tempUnit ?: continue
            val cy = botRect.top + innerPad * 0.8f + i * rowH + rowH * 0.65f
            val dName = dayName(item.dayMillis)
            val lo = WeatherFormat.temperature(item.lowC, u, 0)
            val hi = WeatherFormat.temperature(item.highC, u, 0)
            canvas.drawText(dName, botRect.left + innerPad, cy, dayPaint)
            canvas.drawText(hi, botRect.right - innerPad, cy, highPaint)
            canvas.drawText(lo, botRect.right - innerPad - 40f * density, cy, lowPaint)
        }

        canvas.restore()
        return bitmap
    }

    /**
     * Detailed 7-Day Glass Dashboard (matches Images 7 & 9 — Milano / Kyiv style):
     * - Date, Condition + Temp, City
     * - Sunrise / Daylight / Sunset pill
     * - Rain % pill + Humidity / Wind row
     * - 7 vertical daily capsule pills with High & Low temps
     */
    fun renderFullForecastGlass(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((240 * density).toInt())
        val h = heightPx.coerceAtLeast((240 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val clip = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)

        // Deep smoked frosted glass backdrop
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.parseColor("#CC1D2430"), Color.parseColor("#E6121720"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

        val snapshot = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val isArabic = AppLanguage.locale(AppLanguage.state.value).language == "ar"
        val pad = 16f * density

        val dateStr = SimpleDateFormat("EEEE, h:mm a", AppLanguage.locale(AppLanguage.state.value)).format(Date(weather?.now ?: System.currentTimeMillis()))
        val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 255, 255, 255)
            textSize = (h * 0.042f).coerceIn(9.5f * density, 13f * density)
            typeface = uiFont(context, bold = false)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (h * 0.072f).coerceIn(15f * density, 24f * density)
            typeface = uiFont(context, bold = true)
        }

        val cond = snapshot?.let { displayCondition(localized, it.condition, it.conditionText) } ?: ""
        val temp = snapshot?.let { WeatherFormat.temperature(it.tempC, weather.units.temperature, 0) } ?: "--°"
        val city = snapshot?.locationName ?: localized.getString(R.string.app_name)

        canvas.drawText(dateStr, pad, pad + smallPaint.textSize, smallPaint)
        val titleY = pad + smallPaint.textSize + titlePaint.textSize * 1.25f
        canvas.drawText("$cond  $temp", pad, titleY, titlePaint)
        val cityY = titleY + smallPaint.textSize * 1.45f
        canvas.drawText(TextUtils.ellipsize(city, smallPaint, w - pad * 2f, TextUtils.TruncateAt.END).toString(), pad, cityY, smallPaint)

        // Pill 1: Sunrise — Daylight — Sunset
        val pillH = (h * 0.115f).coerceIn(24f * density, 38f * density)
        val pill1Top = cityY + 10f * density
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 10, 15, 22) }
        val pill1 = RectF(pad, pill1Top, w - pad, pill1Top + pillH)
        canvas.drawRoundRect(pill1, pillH * 0.5f, pillH * 0.5f, pillPaint)

        val sunText = run {
            val sr = snapshot?.extras?.sunriseMillis
            val ss = snapshot?.extras?.sunsetMillis
            if (sr != null && ss != null) {
                val fmt = SimpleDateFormat("h:mm a", AppLanguage.locale(AppLanguage.state.value))
                val mins = ((ss - sr) / 60_000L).coerceAtLeast(0)
                val dur = "${mins / 60}h ${mins % 60}m"
                "${fmt.format(Date(sr))}   —   $dur   —   ${fmt.format(Date(ss))}"
            } else {
                localized.getString(R.string.section_sun)
            }
        }
        val centerPaint = TextPaint(smallPaint).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(sunText, w / 2f, pill1.centerY() + centerPaint.textSize * 0.35f, centerPaint)

        // Pill 2: Rain %
        val pill2Top = pill1.bottom + 8f * density
        val pill2 = RectF(pad, pill2Top, w - pad, pill2Top + pillH)
        canvas.drawRoundRect(pill2, pillH * 0.5f, pillH * 0.5f, pillPaint)
        val rainPct = snapshot?.chanceOfRain ?: 0
        val rainLabel = if (isArabic) "احتمال المطر: $rainPct%" else "Rain: $rainPct%"
        canvas.drawText(rainLabel, w / 2f, pill2.centerY() + centerPaint.textSize * 0.35f, centerPaint)

        // Humidity & Wind split row
        val statsY = pill2.bottom + smallPaint.textSize * 1.65f
        val humStr = if (isArabic) "الرطوبة: ${snapshot?.humidity ?: 0}%" else "Humidity: ${snapshot?.humidity ?: 0}%"
        val windStr = snapshot?.let { WeatherFormat.wind(it.windKph, weather.units.wind) } ?: "--"
        val windLbl = if (isArabic) "الرياح: $windStr" else "Wind: $windStr"
        canvas.drawText(humStr, pad, statsY, smallPaint)
        val rightPaint = TextPaint(smallPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(windLbl, w - pad, statsY, rightPaint)

        // Bottom 7 daily vertical capsules
        val days = snapshot?.daily?.take(7).orEmpty()
        val capTop = statsY + 10f * density
        val capBottom = h - pad
        if (capBottom - capTop > 36f * density && days.isNotEmpty()) {
            val count = days.size.coerceAtMost(7)
            val gap = 5f * density
            val capW = (w - pad * 2f - gap * (count - 1)) / count
            val capBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) }
            val capDayPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 255, 255)
                textSize = (capW * 0.28f).coerceIn(8.5f * density, 12f * density)
                typeface = uiFont(context, bold = false)
                textAlign = Paint.Align.CENTER
            }
            val capHiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (capW * 0.34f).coerceIn(10f * density, 14f * density)
                typeface = Typeface.create(latinFont(context), Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val capLoPaint = TextPaint(capHiPaint).apply {
                color = Color.argb(150, 255, 255, 255)
                typeface = latinFont(context)
            }
            val tempUnit = weather?.units?.temperature
            for (i in 0 until count) {
                val left = pad + i * (capW + gap)
                val rect = RectF(left, capTop, left + capW, capBottom)
                canvas.drawRoundRect(rect, capW * 0.45f, capW * 0.45f, capBg)
                val cx = rect.centerX()
                val d = days[i]
                canvas.drawText(dayName(d.dayMillis).take(4), cx, rect.top + capDayPaint.textSize * 1.7f, capDayPaint)
                if (tempUnit != null) {
                    canvas.drawText(WeatherFormat.temperature(d.highC, tempUnit, 0), cx, rect.bottom - capLoPaint.textSize * 2.1f, capHiPaint)
                    canvas.drawText(WeatherFormat.temperature(d.lowC, tempUnit, 0), cx, rect.bottom - capLoPaint.textSize * 0.85f, capLoPaint)
                }
            }
        }

        drawRim(canvas, w, h, cornerPx, density, Color.argb(60, 255, 255, 255))
        canvas.restore()
        return bitmap
    }

    /**
     * Frosted Glass Card / Weekly Pill Widget (matches Images 11 & 12):
     * - Wide (4x2): Date, huge Temp, Feels-like, ↑ High / ↓ Low pills, and 7-day strip with active day pill
     * - Square (2x2): Centered City, Today, huge Temp, Condition, and Wind / Rain% / Humidity footer
     */
    fun renderGlassPillOrCard(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((160 * density).toInt())
        val h = heightPx.coerceAtLeast((110 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val clip = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)

        // Pure translucent frosted glass gradient (lets real wallpaper shine through!)
        val glass = Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.argb(95, 255, 255, 255), Color.argb(110, 18, 26, 40), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glass)

        val snapshot = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val isArabic = AppLanguage.locale(AppLanguage.state.value).language == "ar"
        val wide = w > h * 1.35f
        val pad = min(w, h) * 0.10f

        if (wide) {
            // Image 12 style: Weekly Frosted Pill
            val dateStr = SimpleDateFormat("EEEE d, MMM", AppLanguage.locale(AppLanguage.state.value)).format(Date(weather?.now ?: System.currentTimeMillis()))
            val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 255, 255, 255)
                textSize = (h * 0.095f).coerceIn(10f * density, 15f * density)
                typeface = uiFont(context, bold = false)
            }
            canvas.drawText(dateStr, pad, pad + datePaint.textSize, datePaint)

            val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (h * 0.36f).coerceIn(32f * density, 62f * density)
                typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            }
            val tempStr = snapshot?.let { WeatherFormat.temperature(it.tempC, weather.units.temperature, 0) } ?: "--°"
            canvas.drawText(tempStr, pad, pad + datePaint.textSize + tempPaint.textSize * 1.05f, tempPaint)

            // Right side: Feels like + High/Low pills
            val rightX = w - pad
            val feelsPaint = TextPaint(datePaint).apply { textAlign = Paint.Align.RIGHT }
            val feelsStr = snapshot?.let {
                val f = WeatherFormat.temperature(it.feelsLikeC, weather.units.temperature, 0)
                if (isArabic) "الإحساس $f" else "Feels like $f"
            } ?: ""
            canvas.drawText(feelsStr, rightX, pad + datePaint.textSize * 1.6f, feelsPaint)

            val hi = snapshot?.let { WeatherFormat.temperature(it.todayHighC(), weather.units.temperature, 0) } ?: "--°"
            val lo = snapshot?.let { WeatherFormat.temperature(it.todayLowC(), weather.units.temperature, 0) } ?: "--°"
            canvas.drawText("↑ $hi   ↓ $lo", rightX, pad + datePaint.textSize * 3.4f, feelsPaint)

            // Bottom 7-day strip with active day highlighted
            val cal = Calendar.getInstance()
            val todayDow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
            val labels = if (isArabic) listOf("أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")
                         else listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
            val stepW = (w - pad * 2f) / 7f
            val stripY = h - pad * 0.85f
            val dowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = (h * 0.085f).coerceIn(9f * density, 13f * density)
                typeface = uiFont(context, bold = true)
                textAlign = Paint.Align.CENTER
            }
            for (i in 0 until 7) {
                val cx = pad + i * stepW + stepW * 0.5f
                val active = (i + 1) == todayDow
                if (active) {
                    val pill = RectF(cx - stepW * 0.44f, stripY - dowPaint.textSize * 1.35f, cx + stepW * 0.44f, stripY + dowPaint.textSize * 0.55f)
                    canvas.drawRoundRect(pill, 10f * density, 10f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                    dowPaint.color = Color.parseColor("#10141A")
                } else {
                    dowPaint.color = Color.argb(210, 255, 255, 255)
                }
                canvas.drawText(labels[i], cx, stripY, dowPaint)
            }
        } else {
            // Image 11 style: Centered Toronto Frosted Glass Card
            val cx = w / 2f
            val cityPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (h * 0.11f).coerceIn(13f * density, 20f * density)
                typeface = uiFont(context, bold = true)
                textAlign = Paint.Align.CENTER
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 255, 255)
                textSize = (h * 0.075f).coerceIn(10f * density, 14f * density)
                typeface = uiFont(context, bold = false)
                textAlign = Paint.Align.CENTER
            }
            val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (h * 0.29f).coerceIn(32f * density, 58f * density)
                typeface = Typeface.create(latinFont(context), Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val city = TextUtils.ellipsize(snapshot?.locationName ?: localized.getString(R.string.app_name), cityPaint, w - pad * 2f, TextUtils.TruncateAt.END).toString()
            canvas.drawText(city, cx, pad + cityPaint.textSize, cityPaint)
            canvas.drawText(localized.getString(R.string.weather_detail_today), cx, pad + cityPaint.textSize + subPaint.textSize * 1.4f, subPaint)

            val temp = snapshot?.let { WeatherFormat.temperature(it.tempC, weather.units.temperature, 0) } ?: "--°"
            val cond = snapshot?.let { displayCondition(localized, it.condition, it.conditionText) } ?: ""
            canvas.drawText(temp, cx, h * 0.62f, tempPaint)
            canvas.drawText(cond, cx, h * 0.74f, subPaint)

            val wind = snapshot?.let { WeatherFormat.wind(it.windKph, weather.units.wind) } ?: "--"
            val rain = "${snapshot?.chanceOfRain ?: 0}%"
            val hum = "${snapshot?.humidity ?: 0}%"
            canvas.drawText("$wind  ·  $rain  ·  $hum", cx, h - pad * 0.85f, subPaint)
        }

        drawRim(canvas, w, h, cornerPx, density, Color.argb(110, 255, 255, 255))
        canvas.restore()
        return bitmap
    }

    private fun drawHighDensityHalftoneCloud(canvas: Canvas, bounds: RectF, condition: WeatherCondition, density: Float) {
        // Fine 34-column halftone grid matching Image 10's crisp high-res dot aesthetic
        val step = (min(bounds.width(), bounds.height()) / 30f).coerceIn(2.0f * density, 4.4f * density)
        val maxDot = step * 0.44f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        val cx = bounds.centerX()
        val cy = bounds.centerY() + bounds.height() * 0.06f
        val rw = bounds.width() * 0.43f
        val rh = bounds.height() * 0.43f

        data class Lobe(val x: Float, val y: Float, val r: Float)
        val lobes = listOf(
            Lobe(cx - rw * 0.48f, cy + rh * 0.25f, rh * 0.56f),
            Lobe(cx - rw * 0.04f, cy - rh * 0.14f, rh * 0.80f),
            Lobe(cx + rw * 0.43f, cy + rh * 0.06f, rh * 0.65f),
            Lobe(cx + rw * 0.74f, cy + rh * 0.32f, rh * 0.47f),
        )
        val baseTop = cy + rh * 0.10f
        val baseBottom = cy + rh * 0.79f

        var y = bounds.top
        while (y <= bounds.bottom) {
            var x = bounds.left
            while (x <= bounds.right) {
                var inside = false
                for (l in lobes) {
                    if (hypot(x - l.x, y - l.y) <= l.r) {
                        inside = true
                        break
                    }
                }
                if (!inside && y in baseTop..baseBottom && x in (cx - rw * 0.48f)..(cx + rw * 0.74f)) {
                    inside = true
                }
                if (inside) {
                    val nx = ((x - bounds.left) / bounds.width()).coerceIn(0f, 1f)
                    val ny = ((y - bounds.top) / bounds.height()).coerceIn(0f, 1f)
                    val shade = (0.14f + 0.90f * nx - 0.34f * ny).coerceIn(0.06f, 1f)
                    val radius = maxDot * (0.24f + 0.76f * shade)
                    paint.color = Color.argb((shade * 255).toInt().coerceIn(24, 255), 255, 255, 255)
                    canvas.drawCircle(x, y, radius, paint)
                }
                x += step
            }
            y += step
        }

        if (condition == WeatherCondition.RAIN || condition == WeatherCondition.HEAVY_RAIN || condition == WeatherCondition.DRIZZLE) {
            paint.color = Color.argb(190, 120, 185, 255)
            val dropY = baseBottom + step * 1.2f
            for (k in -3..3) {
                val dx = cx + k * step * 3.0f
                canvas.drawCircle(dx, dropY + abs(k % 2) * step * 1.1f, maxDot * 0.7f, paint)
            }
        }
    }

    private fun drawCenterCrop(canvas: Canvas, src: Bitmap, dstW: Int, dstH: Int) {
        val srcRatio = src.width.toFloat() / src.height.coerceAtLeast(1)
        val dstRatio = dstW.toFloat() / dstH.coerceAtLeast(1)
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (src.height * dstRatio).roundToInt()
            val left = (src.width - cropW) / 2
            Rect(left, 0, left + cropW, src.height)
        } else {
            val cropH = (src.width / dstRatio).roundToInt()
            val top = (src.height - cropH) / 2
            Rect(0, top, src.width, top + cropH)
        }
        canvas.drawBitmap(src, srcRect, Rect(0, 0, dstW, dstH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawRim(canvas: Canvas, w: Int, h: Int, cornerPx: Float, density: Float, color: Int) {
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f * density
            this.color = color
        }
        canvas.drawRoundRect(RectF(0.6f, 0.6f, w - 0.6f, h - 0.6f), cornerPx, cornerPx, border)
    }

    private fun buildTwoLineSummary(
        context: Context,
        snapshot: dev.bizenx.ghaima.weather.model.WeatherSnapshot?,
        isArabic: Boolean,
    ): Pair<String, String> {
        if (snapshot == null) {
            return if (isArabic) "افتح غيمة" to "لتحديث الطقس" else "Open Ghaima" to "to update weather"
        }
        val now = System.currentTimeMillis()
        val next2h = snapshot.upcomingHours(now).take(2)
        val rainHour = next2h.firstOrNull {
            it.chanceOfRain >= 45 ||
                it.condition == WeatherCondition.RAIN ||
                it.condition == WeatherCondition.HEAVY_RAIN ||
                it.condition == WeatherCondition.DRIZZLE ||
                it.condition == WeatherCondition.THUNDERSTORM
        }
        return if (rainHour != null) {
            val at = formatHour(context, rainHour.timeMillis)
            if (isArabic) "مطر متوقع" to "حوالى $at" else "Rain is expected" to "around $at"
        } else {
            if (isArabic) "لا يوجد مطر متوقع" to "خلال ساعتين" else "No rain is expected" to "in the next 2 hours"
        }
    }

    private fun asciiLinesFor(condition: WeatherCondition, isDay: Boolean): List<String> = when (condition) {
        WeatherCondition.CLEAR -> if (isDay) {
            listOf("   \\  |  /   ", " -- (   ) -- ", "   /  |  \\   ")
        } else {
            listOf("    _.._    ", "  .' .-'`   ", " /  /       ", " \\  '.__    ", "  '._.-'    ")
        }
        WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN, WeatherCondition.DRIZZLE -> listOf(
            "     .---.     ", "  ._.-(   ).   ", " (_.___(___)   ", "  ' ' ' ' ' '  ", " ' ' ' ' ' '   ",
        )
        WeatherCondition.THUNDERSTORM -> listOf(
            "     .---.     ", "  ._.-(   ).   ", " (_.___(___)   ", "    /  /  /    ", "   /_ /_ /     ",
        )
        WeatherCondition.SNOW, WeatherCondition.SLEET, WeatherCondition.HAIL -> listOf(
            "     .---.     ", "  ._.-(   ).   ", " (_.___(___)   ", "  *  *  *  *   ", "   *  *  *     ",
        )
        WeatherCondition.FOG -> listOf(" ~ ~ ~ ~ ~ ~ ~ ", "  ~ ~ ~ ~ ~ ~  ", " ~ ~ ~ ~ ~ ~ ~ ")
        else -> listOf("     .---.     ", "  ._.-(   ).   ", " (_.___(___)   ")
    }

    /**
     * Crops [source] to `(w, h)` with a top-biased vertical anchor (20% from top so tower spires are never cut off)
     * and checks edge density on the left vs right halves: if the monument sits heavily on the left half (under the
     * blurred text), horizontally mirrors the framing so the monument stands clearly on the sharp right half!
     */
    private fun frameLandmarkForRightSide(source: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val srcRatio = source.width.toFloat() / source.height.coerceAtLeast(1)
        val dstRatio = w.toFloat() / h.coerceAtLeast(1)
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (source.height * dstRatio).roundToInt().coerceAtMost(source.width)
            val left = (source.width - cropW) / 2
            Rect(left, 0, left + cropW, source.height)
        } else {
            val cropH = (source.width / dstRatio).roundToInt().coerceAtMost(source.height)
            // Anchor at 20% from top instead of 50% so tall towers/monuments keep their crown visible!
            val top = ((source.height - cropH) * 0.20f).roundToInt().coerceIn(0, (source.height - cropH).coerceAtLeast(0))
            Rect(0, top, source.width, top + cropH)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(source, srcRect, Rect(0, 0, w, h), paint)

        // Compare edge energy on left half vs right half on a tiny 48x48 sample
        val sW = 48
        val sH = 48
        val tiny = Bitmap.createScaledBitmap(out, sW, sH, true)
        val px = IntArray(sW * sH)
        tiny.getPixels(px, 0, sW, 0, 0, sW, sH)
        tiny.recycle()
        var leftEnergy = 0L
        var rightEnergy = 0L
        for (y in 2 until sH - 2) {
            val row = y * sW
            for (x in 1 until sW - 1) {
                val c1 = px[row + x - 1]
                val c2 = px[row + x + 1]
                val l1 = ((c1 shr 16) and 0xFF) * 3 + ((c1 shr 8) and 0xFF) * 6 + (c1 and 0xFF)
                val l2 = ((c2 shr 16) and 0xFF) * 3 + ((c2 shr 8) and 0xFF) * 6 + (c2 and 0xFF)
                val diff = abs(l2 - l1).toLong()
                if (x < sW / 2) leftEnergy += diff else rightEnergy += diff
            }
        }
        if (leftEnergy > (rightEnergy * 1.18f).toLong()) {
            val flipped = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val fc = Canvas(flipped)
            fc.scale(-1f, 1f, w * 0.5f, h * 0.5f)
            fc.drawBitmap(out, 0f, 0f, paint)
            out.recycle()
            return flipped
        }
        return out
    }

    /**
     * Renders a true Gaussian-like frosted blur of [source] over the left half of [canvas],
     * smoothly feathering across 38%..58% so the landmark on the right stays razor-sharp.
     */
    private fun drawBlurredLeftHalf(canvas: Canvas, source: Bitmap, w: Int, h: Int) {
        val smallW = (w / 6).coerceIn(48, 120)
        val smallH = (h / 6).coerceIn(48, 120)
        val small = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val blurred = fastGaussianBlur(small, radius = 6)
        small.recycle()

        val saveId = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
        val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(blurred, null, Rect(0, 0, w, h), drawPaint)
        blurred.recycle()

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
            shader = LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT, Color.TRANSPARENT),
                floatArrayOf(0f, 0.36f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), maskPaint)
        canvas.restoreToCount(saveId)
    }

    private fun fastGaussianBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val r = radius.coerceIn(1, 16)
        val div = r * 2 + 1
        repeat(3) {
            // Horizontal box pass
            for (y in 0 until h) {
                val row = y * w
                var sr = 0; var sg = 0; var sb = 0
                for (i in -r..r) {
                    val c = pix[row + i.coerceIn(0, w - 1)]
                    sr += (c shr 16) and 0xFF
                    sg += (c shr 8) and 0xFF
                    sb += c and 0xFF
                }
                for (x in 0 until w) {
                    tmp[row + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                    val outC = pix[row + (x - r).coerceIn(0, w - 1)]
                    val inC = pix[row + (x + r + 1).coerceIn(0, w - 1)]
                    sr += ((inC shr 16) and 0xFF) - ((outC shr 16) and 0xFF)
                    sg += ((inC shr 8) and 0xFF) - ((outC shr 8) and 0xFF)
                    sb += (inC and 0xFF) - (outC and 0xFF)
                }
            }
            // Vertical box pass
            for (x in 0 until w) {
                var sr = 0; var sg = 0; var sb = 0
                for (i in -r..r) {
                    val c = tmp[i.coerceIn(0, h - 1) * w + x]
                    sr += (c shr 16) and 0xFF
                    sg += (c shr 8) and 0xFF
                    sb += c and 0xFF
                }
                for (y in 0 until h) {
                    pix[y * w + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                    val outC = tmp[(y - r).coerceIn(0, h - 1) * w + x]
                    val inC = tmp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                    sr += ((inC shr 16) and 0xFF) - ((outC shr 16) and 0xFF)
                    sg += ((inC shr 8) and 0xFF) - ((outC shr 8) and 0xFF)
                    sb += (inC and 0xFF) - (outC and 0xFF)
                }
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pix, 0, w, 0, 0, w, h)
        }
    }

    private fun drawPinIcon(canvas: Canvas, cx: Float, cy: Float, size: Float) {
        val r = size * 0.36f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val pinPath = Path().apply {
            addCircle(cx, cy - r * 0.25f, r, Path.Direction.CW)
            moveTo(cx - r * 0.85f, cy + r * 0.05f)
            lineTo(cx, cy + size * 0.55f)
            lineTo(cx + r * 0.85f, cy + r * 0.05f)
            close()
        }
        canvas.drawPath(pinPath, p)
        val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 30, 42, 58) }
        canvas.drawCircle(cx, cy - r * 0.25f, r * 0.38f, hole)
    }

    private fun drawMiniWeatherGlyph(canvas: Canvas, cx: Float, cy: Float, r: Float, condition: WeatherCondition, isDay: Boolean) {
        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFC13B") }
        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(245, 245, 248, 252) }
        val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFE082") }
        when (condition) {
            WeatherCondition.CLEAR -> {
                if (isDay) {
                    canvas.drawCircle(cx, cy, r * 0.78f, sunPaint)
                } else {
                    canvas.drawCircle(cx, cy, r * 0.72f, moonPaint)
                }
            }
            WeatherCondition.PARTLY_CLOUDY -> {
                canvas.drawCircle(cx + r * 0.28f, cy - r * 0.28f, r * 0.56f, if (isDay) sunPaint else moonPaint)
                canvas.drawCircle(cx - r * 0.32f, cy + r * 0.16f, r * 0.44f, cloudPaint)
                canvas.drawCircle(cx + r * 0.12f, cy + r * 0.08f, r * 0.52f, cloudPaint)
                canvas.drawCircle(cx + r * 0.55f, cy + r * 0.22f, r * 0.38f, cloudPaint)
                canvas.drawRoundRect(RectF(cx - r * 0.72f, cy + r * 0.12f, cx + r * 0.90f, cy + r * 0.60f), r * 0.3f, r * 0.3f, cloudPaint)
            }
            else -> {
                canvas.drawCircle(cx - r * 0.26f, cy + r * 0.05f, r * 0.46f, cloudPaint)
                canvas.drawCircle(cx + r * 0.16f, cy - r * 0.08f, r * 0.55f, cloudPaint)
                canvas.drawCircle(cx + r * 0.56f, cy + r * 0.10f, r * 0.40f, cloudPaint)
                canvas.drawRoundRect(RectF(cx - r * 0.68f, cy + r * 0.02f, cx + r * 0.92f, cy + r * 0.50f), r * 0.3f, r * 0.3f, cloudPaint)
            }
        }
    }

    private fun drawWindIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, density: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx - r, cy - r * 0.45f, cx + r * 0.6f, cy - r * 0.45f, p)
        canvas.drawLine(cx - r, cy, cx + r, cy, p)
        canvas.drawLine(cx - r, cy + r * 0.45f, cx + r * 0.35f, cy + r * 0.45f, p)
    }

    private fun drawHumidityIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, density: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val drop = Path().apply {
            moveTo(cx, cy - r * 0.95f)
            quadTo(cx + r * 0.85f, cy + r * 0.15f, cx, cy + r * 0.85f)
            quadTo(cx - r * 0.85f, cy + r * 0.15f, cx, cy - r * 0.95f)
            close()
        }
        canvas.drawPath(drop, p)
    }

    private fun drawEyeIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, density: Float) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
        }
        val eye = Path().apply {
            moveTo(cx - r, cy)
            quadTo(cx, cy - r * 1.05f, cx + r, cy)
            quadTo(cx, cy + r * 1.05f, cx - r, cy)
            close()
        }
        canvas.drawPath(eye, stroke)
        val pupil = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(cx, cy, r * 0.34f, pupil)
    }
}
