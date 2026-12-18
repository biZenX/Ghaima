@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

/*
 * Adapted from Expressive Weather by visiuun (https://github.com/visiuun/expressive-weather)
 * Licensed under CC BY-NC 4.0 (https://creativecommons.org/licenses/by-nc/4.0/).
 * Modified for Ghaima: integrated with Ghaima's WeatherSnapshot/WidgetWeather model and
 * optimized for bilingual Arabic (RTL) & English (LTR) typography and 12-hour localization.
 */

package dev.bizenx.ghaima.weather.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withRotation
import androidx.core.graphics.withTranslation
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.ui.features.weather.displayCondition
import dev.bizenx.ghaima.ui.features.weather.formatHour
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.model.WeatherCondition
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ported directly from Expressive Weather's `WidgetType.kt` (`ChunkyText`), `ShapeStyles.kt` (`ShapeArt` / `MaterialShapes`),
 * and `WidgetArt.kt` (`weather`, `sunArc`, `moonPhase`), adapted for Ghaima's bilingual Arabic/English localization
 * and Material You dynamic wallpaper color schemes.
 */
internal object ExpressiveWidgetsRenderer {

    private val sunPath: Path by lazy { MaterialShapes.Sunny.toPath(Path()) }
    private val cookie9Polygon: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided }
    private val fontCache = HashMap<String, Typeface?>()
    private val artCache = LruCache<String, Bitmap>(48)

    private const val SUN_COLOR = 0xFFFFB627.toInt()
    private const val MOON_COLOR = 0xFFE8E4D8.toInt()
    private const val RAIN_COLOR = 0xFF4A9EFF.toInt()
    private const val BOLT_COLOR = 0xFFFFD23F.toInt()
    private const val CLOUD_LIGHT = 0xFFD3DBE5.toInt()
    private const val CLOUD_DARK = 0xFF98A4B3.toInt()
    private const val SNOW_COLOR = 0xFF9ACDF2.toInt()

    private fun isNightMode(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun schemeFor(context: Context): ColorScheme {
        val dark = isNightMode(context)
        return if (Build.VERSION.SDK_INT >= 31) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (dark) darkColorScheme() else lightColorScheme()
        }
    }

    /** Expressive Weather's Google Sans Flex variable-font baker (`'wght' 600, 'wdth' 118, 'ROND' 100`). */
    private fun chunkyFace(context: Context, weight: Int = 600, width: Int = 118, opsz: Int = 48): Typeface {
        val axes = "'wght' $weight, 'wdth' $width, 'ROND' 100, 'opsz' $opsz, 'slnt' 0"
        return synchronized(fontCache) {
            fontCache.getOrPut(axes) {
                if (Build.VERSION.SDK_INT >= 29) runCatching {
                    val font = android.graphics.fonts.Font.Builder(context.applicationContext.resources, R.font.google_sans_flex)
                        .setFontVariationSettings(axes).build()
                    Typeface.CustomFallbackBuilder(android.graphics.fonts.FontFamily.Builder(font).build()).build()
                }.getOrNull() else null
            }
        } ?: runCatching { ResourcesCompat.getFont(context, R.font.google_sans_flex) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD
    }

    private fun uiFont(context: Context, bold: Boolean = false): Typeface {
        val isArabic = AppLanguage.locale(AppLanguage.state.value).language == "ar"
        if (!isArabic) return chunkyFace(context, weight = if (bold) 600 else 500, width = 104, opsz = 16)
        val res = if (bold) R.font.ibm_plex_sans_arabic_semibold else R.font.ibm_plex_sans_arabic_regular
        return runCatching { ResourcesCompat.getFont(context, res) }.getOrNull()
            ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** Expressive Weather's `ChunkyText`: draws chunky variable-font number with smaller raised `°` on cap line. */
    private fun drawChunkyTemp(
        canvas: Canvas,
        context: Context,
        text: String,
        cx: Float,
        baselineY: Float,
        sizePx: Float,
        maxWidthPx: Float,
        colorArgb: Int,
        align: Paint.Align = Paint.Align.CENTER,
    ) {
        val hasDeg = text.endsWith("°") && text.length > 1
        val body = if (hasDeg) text.dropLast(1) else text
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = colorArgb
            textSize = sizePx
            typeface = chunkyFace(context, weight = 600, width = 118, opsz = 48)
            letterSpacing = -0.044f
        }
        val dp = if (hasDeg) Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = colorArgb
            textSize = sizePx * 0.53f
            typeface = chunkyFace(context, weight = 500, width = 110, opsz = 24)
        } else null

        val b = Rect(); p.getTextBounds(body, 0, body.length, b)
        val db = Rect(); dp?.getTextBounds("°", 0, 1, db)
        var extra = if (dp != null) p.textSize * 0.03f + db.width() else 0f
        if (maxWidthPx > 0f && b.width() + extra > maxWidthPx) {
            val k = maxWidthPx / (b.width() + extra)
            p.textSize *= k
            dp?.let { it.textSize *= k }
            p.getTextBounds(body, 0, body.length, b)
            dp?.getTextBounds("°", 0, 1, db)
            extra = if (dp != null) p.textSize * 0.03f + db.width() else 0f
        }
        val z = Rect(); p.getTextBounds("0", 0, 1, z)
        val totalW = b.width() + extra
        val startX = when (align) {
            Paint.Align.CENTER -> cx - totalW / 2f - b.left
            Paint.Align.RIGHT -> cx - totalW - b.left
            else -> cx - b.left
        }
        canvas.drawText(body, startX, baselineY, p)
        if (dp != null) {
            val degX = startX + b.right + p.textSize * 0.03f - db.left
            val degY = baselineY + z.top - db.top
            canvas.drawText("°", degX, degY, dp)
        }
    }

    /** Expressive Weather's `ShapeGeometry.path` fitting any `MaterialShapes` polygon cleanly. */
    private fun fittedPolygonPath(polygon: RoundedPolygon, w: Float, h: Float, stretch: Boolean = false): Path {
        val path = polygon.toPath(Path())
        val bounds = RectF()
        @Suppress("DEPRECATION") path.computeBounds(bounds, true)
        if (bounds.width() > 0f && bounds.height() > 0f) {
            val m = Matrix()
            m.setRectToRect(bounds, RectF(0f, 0f, w, h), if (stretch) Matrix.ScaleToFit.FILL else Matrix.ScaleToFit.CENTER)
            path.transform(m)
        }
        return path
    }

    /** Expressive Weather's `WidgetArt.weather` glyph using `MaterialShapes.Sunny` + crisp vector clouds/rain/snow/bolt. */
    private fun drawExpressiveWeatherIcon(canvas: Canvas, cond: WeatherCondition, isDay: Boolean, x: Float, y: Float, size: Float) {
        val px = size.toInt().coerceIn(24, 256)
        val key = "ew_${cond.name}_${isDay}_$px"
        val bmp = artCache.get(key) ?: createBitmap(px, px).also { b ->
            val c = Canvas(b)
            val s = px.toFloat()
            fun fill(col: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; style = Paint.Style.FILL }
            fun stroke(col: Int, w: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = col; style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            }
            fun drawSun(sx: Float, sy: Float, sz: Float) {
                val p = Path(sunPath).apply { transform(Matrix().apply { setScale(sz, sz); postTranslate(sx, sy) }) }
                c.drawPath(p, fill(SUN_COLOR))
            }
            fun drawMoon(mx: Float, my: Float, sz: Float) {
                val full = Path().apply { addOval(RectF(mx, my, mx + sz, my + sz), Path.Direction.CW) }
                val cut = Path().apply {
                    addOval(RectF(mx + sz * 0.38f, my - sz * 0.18f, mx + sz * 1.38f, my + sz * 0.82f), Path.Direction.CW)
                }
                full.op(cut, Path.Op.DIFFERENCE)
                c.drawPath(full, fill(MOON_COLOR))
            }
            fun drawCloud(cx: Float, cy: Float, cw: Float, col: Int) {
                val ch = cw * 0.62f
                val p = Path().apply { addCircle(cw * 0.28f, ch * 0.6f, ch * 0.36f, Path.Direction.CW) }
                p.op(Path().apply { addCircle(cw * 0.55f, ch * 0.48f, ch * 0.48f, Path.Direction.CW) }, Path.Op.UNION)
                p.op(Path().apply { addCircle(cw * 0.8f, ch * 0.66f, ch * 0.32f, Path.Direction.CW) }, Path.Op.UNION)
                p.op(Path().apply { addRoundRect(RectF(cw * 0.1f, ch * 0.6f, cw * 0.92f, ch * 0.98f), ch * 0.19f, ch * 0.19f, Path.Direction.CW) }, Path.Op.UNION)
                c.withTranslation(cx, cy) { drawPath(p, fill(col)) }
            }
            fun drawFlake(fx: Float, fy: Float, fr: Float) {
                val p = stroke(SNOW_COLOR, fr * 0.32f)
                for (i in 0 until 3) c.withRotation(i * 60f, fx, fy) { drawLine(fx, fy - fr, fx, fy + fr, p) }
            }

            when (cond) {
                WeatherCondition.CLEAR -> if (isDay) drawSun(0f, 0f, s) else drawMoon(s * 0.12f, s * 0.12f, s * 0.76f)
                WeatherCondition.PARTLY_CLOUDY -> {
                    if (isDay) drawSun(s * 0.28f, 0f, s * 0.68f) else drawMoon(s * 0.38f, s * 0.06f, s * 0.5f)
                    drawCloud(0f, s * 0.32f, s * 0.82f, CLOUD_LIGHT)
                }
                WeatherCondition.CLOUDY, WeatherCondition.UNKNOWN -> {
                    drawCloud(s * 0.22f, s * 0.12f, s * 0.72f, CLOUD_DARK)
                    drawCloud(0f, s * 0.3f, s * 0.86f, CLOUD_LIGHT)
                }
                WeatherCondition.FOG -> {
                    drawCloud(s * 0.08f, s * 0.04f, s * 0.84f, CLOUD_LIGHT)
                    val p = stroke(CLOUD_DARK, s * 0.07f)
                    for (i in 0..2) {
                        val fy = s * (0.72f + i * 0.11f)
                        val x0 = s * (0.12f + (i % 2) * 0.08f)
                        c.drawLine(x0, fy, x0 + s * 0.68f, fy, p)
                    }
                }
                WeatherCondition.DRIZZLE, WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN, WeatherCondition.SLEET -> {
                    drawCloud(s * 0.06f, 0f, s * 0.88f, if (cond == WeatherCondition.DRIZZLE) CLOUD_LIGHT else CLOUD_DARK)
                    val n = if (cond == WeatherCondition.HEAVY_RAIN) 4 else 3
                    val drop = fill(RAIN_COLOR)
                    val streak = stroke(RAIN_COLOR, s * 0.07f)
                    for (i in 0 until n) {
                        val rx = s * (0.26f + i * (0.5f / (n - 1).coerceAtLeast(1)))
                        val ry = s * 0.66f + (i % 2) * s * 0.06f
                        if (cond == WeatherCondition.DRIZZLE) c.drawCircle(rx, ry + s * 0.06f, s * 0.045f, drop)
                        else c.drawLine(rx, ry, rx - s * 0.06f, ry + s * 0.2f, streak)
                    }
                    if (cond == WeatherCondition.SLEET) drawFlake(s * 0.78f, s * 0.86f, s * 0.11f)
                }
                WeatherCondition.SNOW, WeatherCondition.HAIL -> {
                    drawCloud(s * 0.06f, 0f, s * 0.88f, CLOUD_LIGHT)
                    drawFlake(s * 0.3f, s * 0.78f, s * 0.11f)
                    drawFlake(s * 0.56f, s * 0.86f, s * 0.11f)
                    drawFlake(s * 0.8f, s * 0.74f, s * 0.09f)
                }
                WeatherCondition.THUNDERSTORM -> {
                    drawCloud(s * 0.06f, 0f, s * 0.88f, CLOUD_DARK)
                    val bolt = Path().apply {
                        moveTo(s * 0.54f, s * 0.5f); lineTo(s * 0.36f, s * 0.78f); lineTo(s * 0.5f, s * 0.78f)
                        lineTo(s * 0.42f, s * 1.0f); lineTo(s * 0.68f, s * 0.68f); lineTo(s * 0.54f, s * 0.68f)
                        lineTo(s * 0.64f, s * 0.5f); close()
                    }
                    c.drawPath(bolt, fill(BOLT_COLOR))
                    val streak = stroke(RAIN_COLOR, s * 0.06f)
                    c.drawLine(s * 0.26f, s * 0.7f, s * 0.21f, s * 0.86f, streak)
                    c.drawLine(s * 0.8f, s * 0.68f, s * 0.75f, s * 0.84f, streak)
                }
            }
            artCache.put(key, b)
        }
        canvas.drawBitmap(bmp, x, y, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    /**
     * 1. Expressive Shape Widget (Ported from `ShapeWidget.kt` + `ShapeStyles.kt`):
     * Real `MaterialShapes.Cookie9Sided` polygon tinted with Material You `primaryContainer` / `onPrimaryContainer`,
     * Expressive `WidgetArt` glyph, `ChunkyText` temperature, and localized H/L range.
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
        val scheme = schemeFor(context)
        val snap = weather?.snapshot
        val bgArgb = scheme.primaryContainer.toArgb()
        val fgArgb = scheme.onPrimaryContainer.toArgb()
        val softArgb = scheme.onPrimaryContainer.copy(alpha = 0.78f).toArgb()

        val cookie = fittedPolygonPath(cookie9Polygon, w.toFloat(), h.toFloat(), stretch = false)
        canvas.drawPath(cookie, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgArgb })

        val side = min(w, h).toFloat()
        val cx = w * 0.5f
        val cy = h * 0.5f
        val iconSize = side * 0.24f
        drawExpressiveWeatherIcon(
            canvas,
            snap?.condition ?: WeatherCondition.PARTLY_CLOUDY,
            snap?.isDay ?: true,
            cx - iconSize / 2f,
            cy - side * 0.34f,
            iconSize,
        )

        val tempUnit = weather?.units?.temperature
        val tempStr = if (snap != null && tempUnit != null) WeatherFormat.temperature(snap.tempC, tempUnit, 0) else "19°"
        drawChunkyTemp(
            canvas, context, tempStr,
            cx = cx,
            baselineY = cy + side * 0.14f,
            sizePx = (side * 0.28f).coerceIn(24f * density, 68f * density),
            maxWidthPx = side * 0.64f,
            colorArgb = fgArgb,
        )

        val hiLo = if (snap != null && tempUnit != null) {
            "${WeatherFormat.temperature(snap.todayHighC(), tempUnit, 0)} / ${WeatherFormat.temperature(snap.todayLowC(), tempUnit, 0)}"
        } else {
            "23° / 12°"
        }
        val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = softArgb
            textSize = (side * 0.085f).coerceIn(10f * density, 15f * density)
            typeface = uiFont(context, bold = true)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(hiLo, cx, cy + side * 0.32f, smallPaint)
        return bitmap
    }

    /**
     * 2. Expressive Clock & Weather Widget (Material You `surfaceContainer` + `ChunkyText` 12h clock + weather pill).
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
        val scheme = schemeFor(context)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val appLocale = AppLanguage.locale(AppLanguage.state.value)
        val isArabic = appLocale.language == "ar"

        val bgArgb = scheme.surfaceContainerHigh.toArgb()
        val tileArgb = scheme.primaryContainer.toArgb()
        val inkArgb = scheme.onSurface.toArgb()
        val mutedArgb = scheme.onSurfaceVariant.toArgb()
        val pillInkArgb = scheme.onPrimaryContainer.toArgb()

        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgArgb })

        val pad = min(w, h) * 0.14f
        val now = weather?.now ?: System.currentTimeMillis()
        val clockStr = SimpleDateFormat("h:mm", java.util.Locale.US).format(Date(now))
        val amPmStr = SimpleDateFormat("a", appLocale).format(Date(now))
        val dateStr = SimpleDateFormat("EEE, d MMM", appLocale).format(Date(now))

        val pillW = (w * 0.36f).coerceAtLeast(88f * density)
        val pillRect = if (isArabic) {
            RectF(pad, pad * 0.8f, pad + pillW, h - pad * 0.8f)
        } else {
            RectF(w - pad - pillW, pad * 0.8f, w - pad, h - pad * 0.8f)
        }

        // Draw chunky clock on the primary side (Right in Arabic RTL, Left in English LTR)
        val clockSize = (h * 0.42f).coerceIn(26f * density, 54f * density)
        val clockPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkArgb
            textSize = clockSize
            typeface = chunkyFace(context, weight = 600, width = 114, opsz = 48)
            letterSpacing = -0.03f
        }
        val amPmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedArgb
            textSize = (clockSize * 0.34f).coerceIn(10f * density, 15f * density)
            typeface = uiFont(context, bold = true)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedArgb
            textSize = (h * 0.135f).coerceIn(10f * density, 14f * density)
            typeface = uiFont(context, bold = false)
        }
        val clockY = h * 0.56f
        if (isArabic) {
            val rightEdge = w - pad
            val cW = clockPaint.measureText(clockStr)
            canvas.drawText(clockStr, rightEdge - cW, clockY, clockPaint)
            amPmPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(amPmStr, rightEdge - cW - 5f * density, clockY, amPmPaint)
            subPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(dateStr, rightEdge, h - pad * 0.9f, subPaint)
        } else {
            canvas.drawText(clockStr, pad, clockY, clockPaint)
            canvas.drawText(amPmStr, pad + clockPaint.measureText(clockStr) + 5f * density, clockY, amPmPaint)
            canvas.drawText(dateStr, pad, h - pad * 0.9f, subPaint)
        }

        // Expressive M3 Weather Pill
        canvas.drawRoundRect(pillRect, pillRect.height() * 0.34f, pillRect.height() * 0.34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tileArgb })
        val iconSz = pillRect.height() * 0.34f
        drawExpressiveWeatherIcon(
            canvas,
            snap?.condition ?: WeatherCondition.PARTLY_CLOUDY,
            snap?.isDay ?: true,
            pillRect.centerX() - iconSz / 2f,
            pillRect.top + pillRect.height() * 0.08f,
            iconSz,
        )
        val tempUnit = weather?.units?.temperature
        val tempStr = if (snap != null && tempUnit != null) WeatherFormat.temperature(snap.tempC, tempUnit, 0) else "19°"
        drawChunkyTemp(
            canvas, context, tempStr,
            cx = pillRect.centerX(),
            baselineY = pillRect.bottom - pillRect.height() * 0.24f,
            sizePx = (pillRect.height() * 0.30f).coerceIn(16f * density, 30f * density),
            maxWidthPx = pillRect.width() - 12f * density,
            colorArgb = pillInkArgb,
        )
        val cond = snap?.let { displayCondition(localized, it.condition, it.conditionText) }
            ?: localized.getString(R.string.condition_partly_cloudy)
        val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scheme.onPrimaryContainer.copy(alpha = 0.80f).toArgb()
            textSize = (pillRect.height() * 0.135f).coerceIn(8.5f * density, 12f * density)
            typeface = uiFont(context, bold = true)
            textAlign = Paint.Align.CENTER
        }
        val condClip = TextUtils.ellipsize(cond, condPaint, pillRect.width() - 10f * density, TextUtils.TruncateAt.END).toString()
        canvas.drawText(condClip, pillRect.centerX(), pillRect.bottom - pillRect.height() * 0.08f, condPaint)

        return bitmap
    }

    /**
     * 3. Expressive 2x2 Details Grid Widget (Material You tonal tiles + RTL alignment).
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
        val scheme = schemeFor(context)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val isArabic = AppLanguage.locale(AppLanguage.state.value).language == "ar"

        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = scheme.surfaceContainer.toArgb() })

        val pad = 10f * density
        val gap = 8f * density
        val cellW = (w - pad * 2 - gap) / 2f
        val cellH = (h - pad * 2 - gap) / 2f
        val cellCorner = (cornerPx * 0.65f).coerceAtLeast(18f * density)

        val tempUnit = weather?.units?.temperature
        val windUnit = weather?.units?.wind
        val feelsStr = if (snap != null && tempUnit != null) WeatherFormat.temperature(snap.feelsLikeC, tempUnit, 0) else "18°"
        val windStr = if (snap != null && windUnit != null) WeatherFormat.wind(snap.windKph, windUnit) else "11 km/h"
        val humStr = snap?.humidity?.let { "$it%" } ?: "45%"
        val uvStr = snap?.extras?.uvIndex?.let { "${it.toInt()}" } ?: "3"

        val cells = listOf(
            Triple(localized.getString(R.string.weather_detail_feels_like), feelsStr, scheme.primaryContainer.toArgb() to scheme.onPrimaryContainer.toArgb()),
            Triple(localized.getString(R.string.weather_detail_wind), windStr, scheme.secondaryContainer.toArgb() to scheme.onSecondaryContainer.toArgb()),
            Triple(localized.getString(R.string.weather_detail_humidity), humStr, scheme.tertiaryContainer.toArgb() to scheme.onTertiaryContainer.toArgb()),
            Triple(localized.getString(R.string.weather_detail_uv), uvStr, scheme.surfaceContainerHighest.toArgb() to scheme.onSurface.toArgb()),
        )

        cells.forEachIndexed { idx, (label, value, colors) ->
            val col = if (isArabic) (1 - (idx % 2)) else (idx % 2)
            val row = idx / 2
            val left = pad + col * (cellW + gap)
            val top = pad + row * (cellH + gap)
            val rect = RectF(left, top, left + cellW, top + cellH)
            canvas.drawRoundRect(rect, cellCorner, cellCorner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.first })

            val innerPad = 12f * density
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.second
                alpha = 195
                textSize = (cellH * 0.18f).coerceIn(10f * density, 13.5f * density)
                typeface = uiFont(context, bold = true)
                textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.second
                textSize = (cellH * 0.30f).coerceIn(14f * density, 26f * density)
                typeface = chunkyFace(context, weight = 600, width = 112, opsz = 28)
                textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
            }
            val anchorX = if (isArabic) rect.right - innerPad else rect.left + innerPad
            val clippedLabel = TextUtils.ellipsize(label, labelPaint, cellW - innerPad * 2, TextUtils.TruncateAt.END).toString()
            canvas.drawText(clippedLabel, anchorX, rect.top + innerPad + labelPaint.textSize, labelPaint)
            val clippedVal = TextUtils.ellipsize(value, valPaint, cellW - innerPad * 2, TextUtils.TruncateAt.END).toString()
            canvas.drawText(clippedVal, anchorX, rect.bottom - innerPad * 1.1f, valPaint)
        }
        return bitmap
    }

    /**
     * 4. Expressive Sun & Moon Arc Widget (Ported from `WidgetArt.sunArc` & `moonPhase` with Material You colors).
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
        val scheme = schemeFor(context)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val appLocale = AppLanguage.locale(AppLanguage.state.value)
        val isArabic = appLocale.language == "ar"

        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = scheme.surfaceContainerHigh.toArgb() })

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

        // Expressive Weather's dashed daylight arc + horizon line + sun dot
        val arcLeft = pad * 1.3f
        val arcRight = w - pad * 1.3f
        val arcBottom = h * 0.62f
        val arcH = (arcBottom - pad * 1.1f).coerceAtLeast(24f * density)
        val sw = (arcH * 0.065f).coerceIn(2.5f * density, 5f * density)
        val oval = RectF(arcLeft, arcBottom - arcH, arcRight, arcBottom + arcH)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sw
            strokeCap = Paint.Cap.ROUND
            color = scheme.outlineVariant.toArgb()
            pathEffect = DashPathEffect(floatArrayOf(sw * 0.4f, sw * 2.1f), 0f)
        }
        canvas.drawArc(oval, 180f, 180f, false, trackPaint)
        canvas.drawLine(arcLeft, arcBottom, arcRight, arcBottom, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = sw * 0.55f; color = scheme.outlineVariant.copy(alpha = 0.6f).toArgb()
        })

        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sw * 1.35f
            strokeCap = Paint.Cap.ROUND
            color = SUN_COLOR
        }
        canvas.drawArc(oval, 180f, 180f * progress, false, activePaint)

        val a = PI * (1.0 - progress)
        val sx = oval.centerX() + oval.width() * 0.5f * cos(a).toFloat()
        val sy = arcBottom - arcH * sin(a).toFloat()
        canvas.drawCircle(sx, sy, sw * 2.1f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 255, 182, 39) })
        canvas.drawCircle(sx, sy, sw * 1.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SUN_COLOR })

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scheme.onSurfaceVariant.toArgb()
            textSize = 10.5f * density
            typeface = uiFont(context, bold = true)
        }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scheme.onSurface.toArgb()
            textSize = 13f * density
            typeface = chunkyFace(context, weight = 600, width = 106, opsz = 16)
        }
        val startX = if (isArabic) w - pad else pad
        val endX = if (isArabic) pad else w - pad
        labelPaint.textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        valPaint.textAlign = labelPaint.textAlign
        canvas.drawText(localized.getString(R.string.weather_detail_sunrise), startX, h - pad * 1.85f, labelPaint)
        canvas.drawText(srStr, startX, h - pad * 0.75f, valPaint)

        labelPaint.textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        valPaint.textAlign = labelPaint.textAlign
        canvas.drawText(localized.getString(R.string.weather_detail_sunset), endX, h - pad * 1.85f, labelPaint)
        canvas.drawText(ssStr, endX, h - pad * 0.75f, valPaint)

        return bitmap
    }

    /**
     * 5. Expressive Forecast Stack Widget (Material You surface + Chunky hero + 4 expressive hourly capsules).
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
        val scheme = schemeFor(context)
        val snap = weather?.snapshot
        val localized = AppLanguage.localized(context)
        val isArabic = AppLanguage.locale(AppLanguage.state.value).language == "ar"

        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), cornerPx, cornerPx, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = scheme.surfaceContainerHigh.toArgb() })

        val pad = 14f * density
        val tempUnit = weather?.units?.temperature
        val tempStr = if (snap != null && tempUnit != null) WeatherFormat.temperature(snap.tempC, tempUnit, 0) else "19°"

        val tempSize = (h * 0.27f).coerceIn(24f * density, 42f * density)
        drawChunkyTemp(
            canvas, context, tempStr,
            cx = if (isArabic) w - pad else pad,
            baselineY = pad + tempSize * 0.90f,
            sizePx = tempSize,
            maxWidthPx = w * 0.38f,
            colorArgb = scheme.onSurface.toArgb(),
            align = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT,
        )

        val cond = snap?.let { displayCondition(localized, it.condition, it.conditionText) }
            ?: localized.getString(R.string.condition_partly_cloudy)
        val city = snap?.locationName ?: localized.getString(R.string.app_name)
        val infoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scheme.onSurfaceVariant.toArgb()
            textSize = 12f * density
            typeface = uiFont(context, bold = true)
            textAlign = if (isArabic) Paint.Align.LEFT else Paint.Align.RIGHT
        }
        val infoX = if (isArabic) pad else w - pad
        canvas.drawText(TextUtils.ellipsize(city, infoPaint, w * 0.50f, TextUtils.TruncateAt.END).toString(), infoX, pad + infoPaint.textSize * 1.1f, infoPaint)
        canvas.drawText(TextUtils.ellipsize(cond, infoPaint, w * 0.50f, TextUtils.TruncateAt.END).toString(), infoX, pad + infoPaint.textSize * 2.5f, infoPaint)

        // 4 Expressive Hourly Capsules (RTL order in Arabic, LTR order in English)
        val now = weather?.now ?: System.currentTimeMillis()
        val hours = snap?.upcomingHours(now)?.take(4).orEmpty()
        val capCount = 4
        val gap = 8f * density
        val capW = (w - pad * 2 - gap * (capCount - 1)) / capCount
        val capTop = h * 0.45f
        val capBot = h - pad
        val capBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = scheme.secondaryContainer.toArgb() }
        val hTimePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scheme.onSecondaryContainer.copy(alpha = 0.78f).toArgb()
            textSize = 10f * density
            typeface = uiFont(context, bold = false)
            textAlign = Paint.Align.CENTER
        }
        val hTempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scheme.onSecondaryContainer.toArgb()
            textSize = 13.5f * density
            typeface = chunkyFace(context, weight = 600, width = 108, opsz = 16)
            textAlign = Paint.Align.CENTER
        }
        for (i in 0 until capCount) {
            val slot = if (isArabic) (capCount - 1 - i) else i
            val left = pad + slot * (capW + gap)
            val rect = RectF(left, capTop, left + capW, capBot)
            canvas.drawRoundRect(rect, 18f * density, 18f * density, capBg)
            val item = hours.getOrNull(i)
            val label = item?.let { formatHour(localized, it.timeMillis) } ?: "--"
            val tVal = if (item != null && tempUnit != null) WeatherFormat.temperature(item.tempC, tempUnit, 0) else "--°"
            canvas.drawText(label, rect.centerX(), rect.top + rect.height() * 0.28f, hTimePaint)
            val gSize = (rect.height() * 0.28f).coerceIn(14f * density, 24f * density)
            drawExpressiveWeatherIcon(
                canvas,
                item?.condition ?: WeatherCondition.PARTLY_CLOUDY,
                item?.isDay ?: true,
                rect.centerX() - gSize / 2f,
                rect.centerY() - gSize * 0.42f,
                gSize,
            )
            canvas.drawText(tVal, rect.centerX(), rect.bottom - rect.height() * 0.14f, hTempPaint)
        }
        return bitmap
    }
}
