package dev.bizenx.ghaima.weather.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.ui.features.weather.displayCondition
import dev.bizenx.ghaima.ui.features.weather.formatHour
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.model.WeatherCondition
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Material 3 Expressive widget renderers inspired by visiuun/expressive-weather:
 * 1. Expressive Shape (8-lobe scalloped M3 Expressive cookie with hero temp & condition)
 * 2. Expressive Clock & Weather (12h bold expressive clock + live temp + H/L pill)
 * 3. Expressive Details Grid (2x2 M3 tonal tiles: Feels Like, Wind, Humidity, UV)
 * 4. Expressive Sun & Moon (visual solar daylight arc + sunrise/sunset + moon)
 * 5. Expressive Forecast Stack (current hero + rain pill + 4 upcoming hourly capsules)
 */
internal object ExpressiveWidgetsRenderer {

    private fun latinFont(context: Context): Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.google_sans_flex) }.getOrNull()
            ?: Typeface.SANS_SERIF

    private fun uiFont(context: Context, bold: Boolean = false): Typeface {
        val isArabic = AppLanguage.locale(AppLanguage.state.value).language == "ar"
        if (!isArabic) {
            val base = latinFont(context)
            return if (bold) Typeface.create(base, Typeface.BOLD) else base
        }
        val res = if (bold) R.font.ibm_plex_sans_arabic_semibold else R.font.ibm_plex_sans_arabic_regular
        return runCatching { ResourcesCompat.getFont(context, res) }.getOrNull()
            ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun paletteFor(weather: WidgetWeather?): ExpressivePalette {
        val snap = weather?.snapshot
        val isDay = snap?.isDay ?: true
        val cond = snap?.condition ?: WeatherCondition.PARTLY_CLOUDY
        return when {
            !isDay -> ExpressivePalette(
                bgStart = Color.parseColor("#18233A"),
                bgEnd = Color.parseColor("#0F172A"),
                tile = Color.parseColor("#233252"),
                pill = Color.parseColor("#2E4068"),
                accent = Color.parseColor("#93C5FD"),
                ink = Color.WHITE,
                muted = Color.argb(185, 226, 232, 240),
            )
            cond == WeatherCondition.RAIN || cond == WeatherCondition.HEAVY_RAIN || cond == WeatherCondition.THUNDERSTORM -> ExpressivePalette(
                bgStart = Color.parseColor("#1E3A5F"),
                bgEnd = Color.parseColor("#142842"),
                tile = Color.parseColor("#274973"),
                pill = Color.parseColor("#315B8C"),
                accent = Color.parseColor("#7DD3FC"),
                ink = Color.WHITE,
                muted = Color.argb(190, 224, 242, 254),
            )
            else -> ExpressivePalette(
                bgStart = Color.parseColor("#D8E7FF"),
                bgEnd = Color.parseColor("#C2D9FF"),
                tile = Color.parseColor("#EBF3FF"),
                pill = Color.parseColor("#B6D0FF"),
                accent = Color.parseColor("#1D4ED8"),
                ink = Color.parseColor("#0F172A"),
                muted = Color.parseColor("#334155"),
            )
        }
    }

    private data class ExpressivePalette(
        val bgStart: Int,
        val bgEnd: Int,
        val tile: Int,
        val pill: Int,
        val accent: Int,
        val ink: Int,
        val muted: Int,
    )

    /**
     * 1. Material 3 Expressive Scalloped Cookie Shape Weather Widget.
     */
    fun renderExpressiveShape(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((140 * density).toInt())
        val h = heightPx.coerceAtLeast((140 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pal = paletteFor(weather)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)

        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = min(w, h) * 0.47f
        val cookiePath = buildScallopedCookiePath(cx, cy, r, lobes = 8, amplitude = 0.085f)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), pal.bgStart, pal.bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(cookiePath, fillPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
            color = if (pal.ink == Color.WHITE) Color.argb(55, 255, 255, 255) else Color.argb(40, 29, 78, 216)
        }
        canvas.drawPath(cookiePath, strokePaint)

        val tempUnit = weather?.units?.temperature
        val tempStr = if (snap != null && tempUnit != null) WeatherFormat.temperature(snap.tempC, tempUnit, 0) else "19°"
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.ink
            textSize = (r * 0.86f).coerceIn(32f * density, 76f * density)
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = -0.04f
        }
        canvas.drawText(tempStr, cx, cy + tempPaint.textSize * 0.16f, tempPaint)

        val cond = snap?.let { displayCondition(localized, it.condition, it.conditionText) }
            ?: localized.getString(R.string.condition_partly_cloudy)
        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.muted
            textSize = (r * 0.22f).coerceIn(10f * density, 15f * density)
            typeface = uiFont(context, bold = true)
            textAlign = Paint.Align.CENTER
        }
        val condClip = TextUtils.ellipsize(cond, condPaint, r * 1.35f, TextUtils.TruncateAt.END).toString()
        canvas.drawText(condClip, cx, cy + r * 0.56f, condPaint)

        // Small expressive sun/moon dot accent at top
        drawGlyphDot(canvas, cx, cy - r * 0.58f, r * 0.16f, snap?.condition ?: WeatherCondition.PARTLY_CLOUDY, snap?.isDay ?: true, pal.accent)

        return bitmap
    }

    /**
     * 2. Material 3 Expressive Clock & Weather Widget.
     */
    fun renderExpressiveClock(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((220 * density).toInt())
        val h = heightPx.coerceAtLeast((110 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pal = paletteFor(weather)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val appLocale = AppLanguage.locale(AppLanguage.state.value)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), pal.bgStart, pal.bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, bgPaint)

        val pad = min(w, h) * 0.14f
        val now = weather?.now ?: System.currentTimeMillis()
        val clockStr = SimpleDateFormat("h:mm", appLocale).format(Date(now))
        val amPmStr = SimpleDateFormat("a", appLocale).format(Date(now))

        val clockPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.ink
            textSize = (h * 0.44f).coerceIn(28f * density, 58f * density)
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            letterSpacing = -0.03f
        }
        val clockBaseY = h * 0.56f
        canvas.drawText(clockStr, pad, clockBaseY, clockPaint)

        val amPmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.muted
            textSize = (clockPaint.textSize * 0.34f).coerceIn(10f * density, 16f * density)
            typeface = uiFont(context, bold = true)
        }
        val clockW = clockPaint.measureText(clockStr)
        canvas.drawText(amPmStr, pad + clockW + 4f * density, clockBaseY, amPmPaint)

        // Date / City subtitle under clock
        val dateStr = SimpleDateFormat("EEE, d MMM", appLocale).format(Date(now))
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.muted
            textSize = (h * 0.13f).coerceIn(10f * density, 14f * density)
            typeface = uiFont(context, bold = false)
        }
        canvas.drawText(dateStr, pad, h - pad * 0.95f, subPaint)

        // Right-side Expressive Weather Pill
        val pillW = (w * 0.34f).coerceAtLeast(84f * density)
        val pillRect = RectF(w - pad - pillW, pad * 0.85f, w - pad, h - pad * 0.85f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.tile }
        canvas.drawRoundRect(pillRect, pillRect.height() * 0.36f, pillRect.height() * 0.36f, pillPaint)

        val tempUnit = weather?.units?.temperature
        val tempStr = if (snap != null && tempUnit != null) WeatherFormat.temperature(snap.tempC, tempUnit, 0) else "19°"
        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.ink
            textSize = (pillRect.height() * 0.36f).coerceIn(18f * density, 34f * density)
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(tempStr, pillRect.centerX(), pillRect.centerY() + tempPaint.textSize * 0.12f, tempPaint)

        val cond = snap?.let { displayCondition(localized, it.condition, it.conditionText) }
            ?: localized.getString(R.string.condition_partly_cloudy)
        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.muted
            textSize = (pillRect.height() * 0.145f).coerceIn(9f * density, 12.5f * density)
            typeface = uiFont(context, bold = true)
            textAlign = Paint.Align.CENTER
        }
        val condEllip = TextUtils.ellipsize(cond, condPaint, pillRect.width() - 12f * density, TextUtils.TruncateAt.END).toString()
        canvas.drawText(condEllip, pillRect.centerX(), pillRect.bottom - pillRect.height() * 0.16f, condPaint)

        return bitmap
    }

    /**
     * 3. Material 3 Expressive 2x2 Details Grid Widget (Feels Like, Wind, Humidity, UV).
     */
    fun renderExpressiveDetails(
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
        val pal = paletteFor(weather)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), pal.bgStart, pal.bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, bgPaint)

        val pad = 10f * density
        val gap = 8f * density
        val cellW = (w - pad * 2 - gap) / 2f
        val cellH = (h - pad * 2 - gap) / 2f
        val cellCorner = (cornerPx * 0.62f).coerceAtLeast(16f * density)

        val tempUnit = weather?.units?.temperature
        val windUnit = weather?.units?.wind
        val feelsStr = if (snap != null && tempUnit != null) WeatherFormat.temperature(snap.feelsLikeC, tempUnit, 0) else "18°"
        val windStr = if (snap != null && windUnit != null) WeatherFormat.wind(snap.windKph, windUnit) else "11 km/h"
        val humStr = snap?.humidity?.let { "$it%" } ?: "45%"
        val uvStr = snap?.extras?.uvIndex?.let { "${it.toInt()}" } ?: "3"

        val cells = listOf(
            localized.getString(R.string.weather_detail_feels_like) to feelsStr,
            localized.getString(R.string.weather_detail_wind) to windStr,
            localized.getString(R.string.weather_detail_humidity) to humStr,
            localized.getString(R.string.weather_detail_uv) to uvStr,
        )

        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.tile }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.muted
            textSize = (cellH * 0.18f).coerceIn(10f * density, 13.5f * density)
            typeface = uiFont(context, bold = true)
        }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.ink
            textSize = (cellH * 0.30f).coerceIn(14f * density, 26f * density)
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
        }

        cells.forEachIndexed { idx, (label, value) ->
            val col = idx % 2
            val row = idx / 2
            val left = pad + col * (cellW + gap)
            val top = pad + row * (cellH + gap)
            val rect = RectF(left, top, left + cellW, top + cellH)
            canvas.drawRoundRect(rect, cellCorner, cellCorner, tilePaint)

            val innerPad = 12f * density
            val clippedLabel = TextUtils.ellipsize(label, labelPaint, cellW - innerPad * 2, TextUtils.TruncateAt.END).toString()
            canvas.drawText(clippedLabel, rect.left + innerPad, rect.top + innerPad + labelPaint.textSize, labelPaint)
            val clippedVal = TextUtils.ellipsize(value, valPaint, cellW - innerPad * 2, TextUtils.TruncateAt.END).toString()
            canvas.drawText(clippedVal, rect.left + innerPad, rect.bottom - innerPad * 1.15f, valPaint)
        }

        return bitmap
    }

    /**
     * 4. Material 3 Expressive Sun & Moon Arc Widget.
     */
    fun renderExpressiveSunMoon(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((220 * density).toInt())
        val h = heightPx.coerceAtLeast((120 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pal = paletteFor(weather)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val appLocale = AppLanguage.locale(AppLanguage.state.value)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), pal.bgStart, pal.bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, bgPaint)

        val pad = 16f * density
        val sunrise = snap?.extras?.sunriseMillis
        val sunset = snap?.extras?.sunsetMillis
        val now = weather?.now ?: System.currentTimeMillis()
        val fmt = SimpleDateFormat("h:mm a", appLocale)
        val srStr = sunrise?.let { fmt.format(Date(it)) } ?: "6:10"
        val ssStr = sunset?.let { fmt.format(Date(it)) } ?: "5:45"

        val progress = if (sunrise != null && sunset != null && sunset > sunrise) {
            ((now - sunrise).toFloat() / (sunset - sunrise).toFloat()).coerceIn(0f, 1f)
        } else {
            0.45f
        }

        // Draw expressive daylight arc
        val arcLeft = pad * 1.4f
        val arcRight = w - pad * 1.4f
        val arcY = h * 0.64f
        val arcR = (arcRight - arcLeft) * 0.5f
        val arcRect = RectF(arcLeft, arcY - arcR * 0.55f, arcRight, arcY + arcR * 0.55f)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f * density
            strokeCap = Paint.Cap.ROUND
            color = pal.pill
        }
        canvas.drawArc(arcRect, 180f, 180f, false, trackPaint)

        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.5f * density
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#F59E0B")
        }
        canvas.drawArc(arcRect, 180f, 180f * progress, false, activePaint)

        // Sun position dot on arc
        val angleRad = PI * (1.0 - progress)
        val dotX = arcRect.centerX() + (arcRect.width() * 0.5f) * cos(angleRad).toFloat()
        val dotY = arcRect.centerY() - (arcRect.height() * 0.5f) * sin(angleRad).toFloat()
        val dotGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 251, 191, 36) }
        val dotCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBF24") }
        canvas.drawCircle(dotX, dotY, 10f * density, dotGlow)
        canvas.drawCircle(dotX, dotY, 6f * density, dotCore)

        // Bottom Sunrise / Sunset labels
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.muted
            textSize = 10.5f * density
            typeface = uiFont(context, bold = true)
        }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.ink
            textSize = 13f * density
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
        }
        canvas.drawText(localized.getString(R.string.weather_detail_sunrise), pad, h - pad * 1.85f, labelPaint)
        canvas.drawText(srStr, pad, h - pad * 0.8f, valPaint)

        labelPaint.textAlign = Paint.Align.RIGHT
        valPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(localized.getString(R.string.weather_detail_sunset), w - pad, h - pad * 1.85f, labelPaint)
        canvas.drawText(ssStr, w - pad, h - pad * 0.8f, valPaint)

        return bitmap
    }

    /**
     * 5. Material 3 Expressive Forecast Stack Widget (Hero + Rain pill + 4 hourly capsules).
     */
    fun renderExpressiveStack(
        context: Context,
        weather: WidgetWeather?,
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        density: Float,
    ): Bitmap {
        val w = widthPx.coerceAtLeast((240 * density).toInt())
        val h = heightPx.coerceAtLeast((150 * density).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pal = paletteFor(weather)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), pal.bgStart, pal.bgEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, bgPaint)

        val pad = 14f * density
        val tempUnit = weather?.units?.temperature
        val tempStr = if (snap != null && tempUnit != null) WeatherFormat.temperature(snap.tempC, tempUnit, 0) else "19°"

        val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.ink
            textSize = (h * 0.28f).coerceIn(24f * density, 44f * density)
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
        }
        val topY = pad + tempPaint.textSize * 0.92f
        canvas.drawText(tempStr, pad, topY, tempPaint)

        // Condition + City
        val cond = snap?.let { displayCondition(localized, it.condition, it.conditionText) }
            ?: localized.getString(R.string.condition_partly_cloudy)
        val infoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.muted
            textSize = 12f * density
            typeface = uiFont(context, bold = true)
            textAlign = Paint.Align.RIGHT
        }
        val city = snap?.locationName ?: localized.getString(R.string.app_name)
        val rightX = w - pad
        canvas.drawText(TextUtils.ellipsize(city, infoPaint, w * 0.48f, TextUtils.TruncateAt.END).toString(), rightX, pad + infoPaint.textSize * 1.1f, infoPaint)
        canvas.drawText(TextUtils.ellipsize(cond, infoPaint, w * 0.48f, TextUtils.TruncateAt.END).toString(), rightX, pad + infoPaint.textSize * 2.5f, infoPaint)

        // Bottom 4 Expressive Hourly Capsules
        val now = weather?.now ?: System.currentTimeMillis()
        val hours = snap?.upcomingHours(now)?.take(4).orEmpty()
        val capCount = 4
        val gap = 8f * density
        val capW = (w - pad * 2 - gap * (capCount - 1)) / capCount
        val capTop = h * 0.48f
        val capBot = h - pad
        val capBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.tile }
        val hTimePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.muted
            textSize = 10.5f * density
            typeface = uiFont(context, bold = false)
            textAlign = Paint.Align.CENTER
        }
        val hTempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.ink
            textSize = 14.5f * density
            typeface = Typeface.create(latinFont(context), Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        for (i in 0 until capCount) {
            val left = pad + i * (capW + gap)
            val rect = RectF(left, capTop, left + capW, capBot)
            canvas.drawRoundRect(rect, 16f * density, 16f * density, capBg)
            val item = hours.getOrNull(i)
            val label = item?.let { formatHour(localized, it.timeMillis) } ?: "--"
            val tVal = if (item != null && tempUnit != null) WeatherFormat.temperature(item.tempC, tempUnit, 0) else "--°"
            canvas.drawText(label, rect.centerX(), rect.top + rect.height() * 0.36f, hTimePaint)
            canvas.drawText(tVal, rect.centerX(), rect.bottom - rect.height() * 0.22f, hTempPaint)
        }

        return bitmap
    }

    private fun buildScallopedCookiePath(cx: Float, cy: Float, radius: Float, lobes: Int, amplitude: Float): Path {
        val path = Path()
        val steps = 180
        for (i in 0..steps) {
            val theta = (2.0 * PI * i) / steps
            val r = radius * (1.0f + amplitude * cos(lobes * theta).toFloat())
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun drawGlyphDot(canvas: Canvas, cx: Float, cy: Float, r: Float, condition: WeatherCondition, isDay: Boolean, accent: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                condition == WeatherCondition.CLEAR && isDay -> Color.parseColor("#F59E0B")
                !isDay -> Color.parseColor("#FDE68A")
                else -> accent
            }
        }
        canvas.drawCircle(cx, cy, r, p)
    }
}
