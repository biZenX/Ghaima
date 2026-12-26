/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.activities

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.view.Surface as AndroidSurface
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.ui.theme.LocalizedTheme
import dev.bizenx.ghaima.ui.theme.Text
import dev.bizenx.ghaima.weather.WeatherRepository
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

class SkyViewfinderActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            LocalizedTheme(darkTheme = true) {
                SkyViewfinderScreen(onClose = { finish() })
            }
        }
    }
}

private data class CatalogStar(
    val name: String,
    val raHours: Double, // J2000 Right Ascension in hours (0..24)
    val decDeg: Double,  // J2000 Declination in degrees (-90..+90)
    val mag: Float,      // Visual magnitude
    val tint: Color,     // Spectral color
)

private data class ProjectedBody(
    val name: String,
    val azDeg: Double,
    val altDeg: Double,
    val mag: Float? = null,
)

// True J2000 astronomical coordinates & spectral tints of 27 brightest stars
private val STAR_CATALOG = listOf(
    CatalogStar("Polaris", 2.530, 89.264, 1.98f, Color(0xFFFFF4D6)),
    CatalogStar("Sirius", 6.752, -16.716, -1.46f, Color(0xFFDCEBFF)),
    CatalogStar("Canopus", 6.399, -52.696, -0.74f, Color(0xFFFFF7E6)),
    CatalogStar("Arcturus", 14.261, 19.182, -0.05f, Color(0xFFFFD08E)),
    CatalogStar("Vega", 18.616, 38.784, 0.03f, Color(0xFFCDE4FF)),
    CatalogStar("Capella", 5.278, 45.998, 0.08f, Color(0xFFFFEAB0)),
    CatalogStar("Rigel", 5.242, -8.202, 0.13f, Color(0xFFC4DEFF)),
    CatalogStar("Procyon", 7.655, 5.225, 0.34f, Color(0xFFFFF6DE)),
    CatalogStar("Betelgeuse", 5.919, 7.407, 0.50f, Color(0xFFFFA870)),
    CatalogStar("Altair", 19.846, 8.868, 0.76f, Color(0xFFE6F0FF)),
    CatalogStar("Aldebaran", 4.599, 16.509, 0.86f, Color(0xFFFFB878)),
    CatalogStar("Antares", 16.490, -26.432, 0.96f, Color(0xFFFF8F66)),
    CatalogStar("Spica", 13.420, -11.161, 0.97f, Color(0xFFC2DCFF)),
    CatalogStar("Pollux", 7.755, 28.026, 1.14f, Color(0xFFFFDC9C)),
    CatalogStar("Fomalhaut", 22.961, -29.622, 1.16f, Color(0xFFE3EEFF)),
    CatalogStar("Deneb", 20.690, 45.280, 1.25f, Color(0xFFE6F1FF)),
    CatalogStar("Regulus", 10.140, 11.967, 1.36f, Color(0xFFC8E0FF)),
    CatalogStar("Bellatrix", 5.419, 6.350, 1.64f, Color(0xFFC8DEFF)),
    CatalogStar("Alnilam", 5.603, -1.202, 1.69f, Color(0xFFC8DEFF)),
    CatalogStar("Alnitak", 5.679, -1.943, 1.77f, Color(0xFFC8DEFF)),
    CatalogStar("Mintaka", 5.533, -0.299, 2.23f, Color(0xFFC8DEFF)),
    CatalogStar("Saiph", 5.796, -9.670, 2.09f, Color(0xFFC8DEFF)),
    CatalogStar("Dubhe", 11.062, 61.751, 1.79f, Color(0xFFFFDC9E)),
    CatalogStar("Merak", 11.031, 56.382, 2.37f, Color(0xFFE6F0FF)),
    CatalogStar("Alkaid", 13.792, 49.313, 1.86f, Color(0xFFC8E0FF)),
    CatalogStar("Caph", 0.153, 59.150, 2.28f, Color(0xFFFFF5DC)),
    CatalogStar("Schedar", 0.675, 56.537, 2.24f, Color(0xFFFFD496)),
)

private val CONSTELLATION_EDGES = listOf(
    // Orion
    "Betelgeuse" to "Bellatrix",
    "Bellatrix" to "Mintaka",
    "Mintaka" to "Alnilam",
    "Alnilam" to "Alnitak",
    "Alnitak" to "Betelgeuse",
    "Mintaka" to "Rigel",
    "Alnitak" to "Saiph",
    "Rigel" to "Saiph",
    // Summer Triangle
    "Vega" to "Deneb",
    "Deneb" to "Altair",
    "Altair" to "Vega",
    // Winter Triangle
    "Sirius" to "Betelgeuse",
    "Betelgeuse" to "Procyon",
    "Procyon" to "Sirius",
    // Ursa Major pointer & handle
    "Dubhe" to "Merak",
    "Dubhe" to "Alkaid",
    // Cassiopeia
    "Caph" to "Schedar",
)

/**
 * Astronomical coordinate conversions:
 * - Julian Days since J2000.0 (2000-01-01 12:00 UTC)
 * - Greenwich & Local Sidereal Time (LST)
 * - Equatorial (RA, Dec) -> Horizontal (Altitude, Azimuth) for observer's real (lat, lon)
 */
private object SkyAstronomy {
    fun julianDaysSinceJ2000(utcMillis: Long): Double = (utcMillis / 86_400_000.0) - 10957.5

    fun localSiderealTimeDeg(utcMillis: Long, lonDeg: Double): Double {
        val d = julianDaysSinceJ2000(utcMillis)
        val gmst = (280.46061837 + 360.98564736629 * d) % 360.0
        return ((gmst + lonDeg) % 360.0 + 360.0) % 360.0
    }

    fun equatorialToHorizontal(
        raDeg: Double,
        decDeg: Double,
        latDeg: Double,
        lstDeg: Double,
    ): Pair<Double, Double> {
        val haRad = Math.toRadians(((lstDeg - raDeg) % 360.0 + 360.0) % 360.0)
        val decRad = Math.toRadians(decDeg)
        val latRad = Math.toRadians(latDeg)

        val sinAlt = (sin(decRad) * sin(latRad) + cos(decRad) * cos(latRad) * cos(haRad)).coerceIn(-1.0, 1.0)
        val altRad = asin(sinAlt)

        val y = -sin(haRad) * cos(decRad)
        val x = sin(decRad) * cos(latRad) - cos(decRad) * sin(latRad) * cos(haRad)
        val azDeg = (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
        return azDeg to Math.toDegrees(altRad)
    }

    // High-accuracy Sun equatorial coordinates (NOAA / Meeus, <0.02 deg error)
    fun sunPosition(utcMillis: Long, latDeg: Double, lonDeg: Double): Pair<Double, Double> {
        val d = julianDaysSinceJ2000(utcMillis)
        val g = Math.toRadians((357.529 + 0.98560028 * d) % 360.0)
        val q = (280.459 + 0.98564736 * d) % 360.0
        val lambda = Math.toRadians(q + 1.915 * sin(g) + 0.020 * sin(2 * g))
        val eps = Math.toRadians(23.439 - 0.00000036 * d)
        val raDeg = (Math.toDegrees(atan2(cos(eps) * sin(lambda), cos(lambda))) + 360.0) % 360.0
        val decDeg = Math.toDegrees(asin((sin(eps) * sin(lambda)).coerceIn(-1.0, 1.0)))
        val lst = localSiderealTimeDeg(utcMillis, lonDeg)
        return equatorialToHorizontal(raDeg, decDeg, latDeg, lst)
    }

    // Meeus simplified lunar position (~1 deg accuracy)
    fun moonPosition(utcMillis: Long, latDeg: Double, lonDeg: Double): Pair<Double, Double> {
        val d = julianDaysSinceJ2000(utcMillis)
        val l = (218.316 + 13.176396 * d) % 360.0
        val m = Math.toRadians((134.963 + 13.064993 * d) % 360.0)
        val f = Math.toRadians((93.272 + 13.229350 * d) % 360.0)
        val lonEcl = Math.toRadians(l + 6.289 * sin(m))
        val latEcl = Math.toRadians(5.128 * sin(f))
        val eps = Math.toRadians(23.439 - 0.00000036 * d)
        val raRad = atan2(sin(lonEcl) * cos(eps) - tan(latEcl) * sin(eps), cos(lonEcl))
        val decRad = asin((sin(latEcl) * cos(eps) + cos(latEcl) * sin(eps) * sin(lonEcl)).coerceIn(-1.0, 1.0))
        val raDeg = (Math.toDegrees(raRad) + 360.0) % 360.0
        val decDeg = Math.toDegrees(decRad)
        val lst = localSiderealTimeDeg(utcMillis, lonDeg)
        return equatorialToHorizontal(raDeg, decDeg, latDeg, lst)
    }
}

@Composable
private fun SkyViewfinderScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val loc = remember { WeatherRepository.lastFetchLocation() }
    val obsLat = loc?.latitude ?: 30.0444
    val obsLon = loc?.longitude ?: 31.2357

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var azimuth by remember { mutableFloatStateOf(160f) }
    var altitude by remember { mutableFloatStateOf(30f) }
    var manualOffsetAz by remember { mutableFloatStateOf(0f) }
    var manualOffsetAlt by remember { mutableFloatStateOf(0f) }
    var cameraEnabled by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraEnabled = granted
    }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val rotMatrix = FloatArray(9)
        val remapped = FloatArray(9)
        val orient = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                SensorManager.remapCoordinateSystem(rotMatrix, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
                SensorManager.getOrientation(remapped, orient)
                val az = ((Math.toDegrees(orient[0].toDouble()).toFloat() + 360f) % 360f)
                val alt = (-Math.toDegrees(orient[1].toDouble()).toFloat()).coerceIn(-45f, 89f)
                // Smooth circular low-pass filter to eliminate sensor jitter
                val deltaAz = ((az - azimuth + 540f) % 360f) - 180f
                azimuth = ((azimuth + deltaAz * 0.14f) % 360f + 360f) % 360f
                altitude += (alt - altitude) * 0.14f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (rotationSensor != null) {
            sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose { sm?.unregisterListener(listener) }
    }

    val viewAz = ((azimuth + manualOffsetAz) % 360f + 360f) % 360f
    val viewAlt = (altitude + manualOffsetAlt).coerceIn(-35f, 88f)

    // Real astronomical positions for observer's GPS & UTC clock
    val lst = remember(nowMs, obsLon) { SkyAstronomy.localSiderealTimeDeg(nowMs, obsLon) }
    val (sunAz, sunAlt) = remember(nowMs, obsLat, obsLon) { SkyAstronomy.sunPosition(nowMs, obsLat, obsLon) }
    val (moonAz, moonAlt) = remember(nowMs, obsLat, obsLon) { SkyAstronomy.moonPosition(nowMs, obsLat, obsLon) }
    val starsHorizontal = remember(lst, obsLat) {
        STAR_CATALOG.map { star ->
            val (az, alt) = SkyAstronomy.equatorialToHorizontal(star.raHours * 15.0, star.decDeg, obsLat, lst)
            star to (az to alt)
        }
    }

    val labelSun = stringResource(R.string.sky_body_sun)
    val labelMoon = stringResource(R.string.sky_body_moon)
    val cardinals = listOf(
        0f to stringResource(R.string.compass_n),
        90f to stringResource(R.string.compass_e),
        180f to stringResource(R.string.compass_s),
        270f to stringResource(R.string.compass_w),
    )

    // Find closest celestial body locked near crosshair (< 9 degrees angular distance)
    val lockedTarget = remember(viewAz, viewAlt, sunAz, sunAlt, moonAz, moonAlt, starsHorizontal) {
        val candidates = buildList {
            add(ProjectedBody(labelSun, sunAz, sunAlt))
            add(ProjectedBody(labelMoon, moonAz, moonAlt))
            starsHorizontal.forEach { (star, pos) ->
                if (pos.second > -5.0) add(ProjectedBody(star.name, pos.first, pos.second, star.mag))
            }
        }
        candidates.minByOrNull { b ->
            val dAz = (((b.azDeg - viewAz + 540.0) % 360.0) - 180.0) * cos(Math.toRadians(viewAlt.toDouble()))
            val dAlt = b.altDeg - viewAlt
            hypot(dAz, dAlt)
        }?.takeIf { b ->
            val dAz = (((b.azDeg - viewAz + 540.0) % 360.0) - 180.0) * cos(Math.toRadians(viewAlt.toDouble()))
            val dAlt = b.altDeg - viewAlt
            hypot(dAz, dAlt) <= 9.0
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF030712), Color(0xFF0A142C), Color(0xFF142447)),
                ),
            )
            .pointerInput(Unit) {
                detectDragGestures { _, drag ->
                    manualOffsetAz = (manualOffsetAz - drag.x * 0.20f) % 360f
                    manualOffsetAlt = (manualOffsetAlt + drag.y * 0.16f).coerceIn(-60f, 60f)
                }
            },
    ) {
        if (cameraEnabled) {
            Camera2SkyPreview(modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color(0x40030712)))
        }

        Canvas(Modifier.fillMaxSize()) {
            val fovX = 64f
            val fovY = fovX * (size.height / size.width.coerceAtLeast(1f))
            val textPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 11.5.dp.toPx()
                color = android.graphics.Color.argb(225, 230, 242, 255)
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val dimPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 10.dp.toPx()
                color = android.graphics.Color.argb(150, 175, 205, 240)
                textAlign = android.graphics.Paint.Align.CENTER
            }

            fun project(azDeg: Double, altDeg: Double): Offset? {
                val dAz = (((azDeg - viewAz + 540.0) % 360.0) - 180.0).toFloat()
                val dAlt = (altDeg - viewAlt).toFloat()
                if (abs(dAz) > fovX * 0.72f || abs(dAlt) > fovY * 0.72f) return null
                val x = size.width / 2f + (dAz / fovX) * size.width
                val y = size.height / 2f - (dAlt / fovY) * size.height
                return Offset(x, y)
            }

            // Altitude grid rings (0°, 30°, 60°)
            for (altRing in listOf(0.0, 30.0, 60.0)) {
                val y = size.height / 2f - ((altRing - viewAlt) / fovY).toFloat() * size.height
                if (y in -20f..(size.height + 20f)) {
                    drawLine(
                        color = if (altRing == 0.0) Color(0x887CC4FF) else Color(0x287CC4FF),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (altRing == 0.0) 1.6.dp.toPx() else 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                    )
                }
            }

            // Compass degree ticks along horizon every 15°
            for (deg in 0 until 360 step 15) {
                project(deg.toDouble(), 0.0)?.let { pt ->
                    val major = deg % 90 == 0
                    val tickH = if (major) 9.dp.toPx() else 5.dp.toPx()
                    drawLine(Color(0x997CC4FF), Offset(pt.x, pt.y - tickH / 2f), Offset(pt.x, pt.y + tickH / 2f), 1.4.dp.toPx())
                    if (!major && deg % 30 == 0) {
                        drawContext.canvas.nativeCanvas.drawText("${deg}°", pt.x, pt.y + 15.dp.toPx(), dimPaint)
                    }
                }
            }

            // Cardinal markers (N/E/S/W)
            cardinals.forEach { (deg, label) ->
                project(deg.toDouble(), 0.0)?.let { pt ->
                    drawCircle(Color(0xFF7CC4FF), 3.5.dp.toPx(), pt)
                    drawContext.canvas.nativeCanvas.drawText(label, pt.x, pt.y + 20.dp.toPx(), textPaint)
                }
            }

            // Constellation connecting lines
            val starPosByName = starsHorizontal.associate { (s, pos) -> s.name to pos }
            CONSTELLATION_EDGES.forEach { (aName, bName) ->
                val aPos = starPosByName[aName]
                val bPos = starPosByName[bName]
                if (aPos != null && bPos != null && (aPos.second > -10.0 || bPos.second > -10.0)) {
                    val a = project(aPos.first, aPos.second)
                    val b = project(bPos.first, bPos.second)
                    if (a != null && b != null) {
                        drawLine(Color(0x5A99C2FF), a, b, strokeWidth = 1.25.dp.toPx())
                    }
                }
            }

            // Real stars with spectral tint & magnitude-based radius
            starsHorizontal.forEach { (star, pos) ->
                if (pos.second < -8.0) return@forEach
                project(pos.first, pos.second)?.let { pt ->
                    val r = ((2.7f - star.mag * 0.45f).coerceIn(1.9f, 4.8f)).dp.toPx()
                    drawCircle(star.tint.copy(alpha = 0.28f), r * 2.6f, pt)
                    drawCircle(star.tint, r, pt)
                    if (star.mag <= 2.1f) {
                        drawContext.canvas.nativeCanvas.drawText(star.name, pt.x, pt.y - r - 6.dp.toPx(), textPaint)
                    }
                }
            }

            // Real Sun
            project(sunAz, sunAlt)?.let { pt ->
                drawCircle(Color(0x44FFD166), 34.dp.toPx(), pt)
                drawCircle(Color(0x88FFD166), 20.dp.toPx(), pt)
                drawCircle(Color(0xFFFFE082), 13.dp.toPx(), pt)
                drawContext.canvas.nativeCanvas.drawText(labelSun, pt.x, pt.y + 30.dp.toPx(), textPaint)
            }

            // Real Moon
            project(moonAz, moonAlt)?.let { pt ->
                drawCircle(Color(0x44C9D6FF), 26.dp.toPx(), pt)
                drawCircle(Color(0xFFEAF0FF), 11.5.dp.toPx(), pt)
                drawContext.canvas.nativeCanvas.drawText(labelMoon, pt.x, pt.y + 27.dp.toPx(), textPaint)
            }

            // Highlight locked celestial target
            lockedTarget?.let { target ->
                project(target.azDeg, target.altDeg)?.let { pt ->
                    drawCircle(Color(0xCCFFD166), 18.dp.toPx(), pt, style = Stroke(1.8.dp.toPx()))
                }
            }

            // Center precision reticle
            val cx = size.width / 2f
            val cy = size.height / 2f
            val arm = 12.dp.toPx()
            drawCircle(
                color = if (lockedTarget != null) Color(0xCCFFD166) else Color(0x44FFFFFF),
                radius = 22.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(1.2.dp.toPx()),
            )
            drawLine(Color(0x66FFFFFF), Offset(cx - arm, cy), Offset(cx + arm, cy), 1.dp.toPx())
            drawLine(Color(0x66FFFFFF), Offset(cx, cy - arm), Offset(cx, cy + arm), 1.dp.toPx())
        }

        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(color = Color(0x88101828), shape = CircleShape) {
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_close_24),
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
            }
            Surface(color = Color(0x88101828), shape = RoundedCornerShape(18.dp)) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.sky_viewfinder_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Text(
                        text = "${viewAz.roundToInt()}° · ${viewAlt.roundToInt()}°",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB5C7E8),
                    )
                }
            }
            Surface(color = if (cameraEnabled) Color(0xCC2E7DFF) else Color(0x88101828), shape = CircleShape) {
                IconButton(
                    onClick = {
                        if (cameraEnabled) {
                            cameraEnabled = false
                        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            cameraEnabled = true
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(if (cameraEnabled) R.drawable.rounded_visibility_24 else R.drawable.rounded_visibility_off_24),
                        contentDescription = stringResource(R.string.sky_viewfinder_camera_toggle),
                        tint = Color.White,
                    )
                }
            }
        }

        // Bottom target lock card OR hint pill
        Surface(
            color = Color(0xAA101828),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp, start = 20.dp, end = 20.dp),
        ) {
            if (lockedTarget != null) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = lockedTarget.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFD166),
                    )
                    val info = buildString {
                        append("${lockedTarget.azDeg.roundToInt()}° · ${lockedTarget.altDeg.roundToInt()}°")
                        lockedTarget.mag?.let { append(" · mag ${"%.1f".format(it)}") }
                    }
                    Text(
                        text = info,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFD6E3FF),
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.sky_viewfinder_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFD6E3FF),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun Camera2SkyPreview(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var cameraDevice by remember { mutableStateOf<CameraDevice?>(null) }
    var captureSession by remember { mutableStateOf<CameraCaptureSession?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { captureSession?.close() }
            runCatching { cameraDevice?.close() }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        runCatching {
                            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
                            val backId = manager.cameraIdList.firstOrNull { id ->
                                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                                    CameraCharacteristics.LENS_FACING_BACK
                            } ?: manager.cameraIdList.firstOrNull() ?: return

                            val chars = manager.getCameraCharacteristics(backId)
                            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                            val previewSize = map?.getOutputSizes(SurfaceTexture::class.java)
                                ?.minByOrNull { s -> abs(s.width * s.height - width * height) }
                            if (previewSize != null && width > 0 && height > 0) {
                                st.setDefaultBufferSize(previewSize.width, previewSize.height)
                                // Center-crop aspect ratio matrix so the live camera feed is never stretched
                                val viewRatio = width.toFloat() / height.toFloat()
                                val bufRatio = previewSize.height.toFloat() / previewSize.width.toFloat()
                                val scaleX = if (bufRatio > viewRatio) bufRatio / viewRatio else 1f
                                val scaleY = if (bufRatio < viewRatio) viewRatio / bufRatio else 1f
                                val matrix = Matrix().apply {
                                    setScale(scaleX, scaleY, width / 2f, height / 2f)
                                }
                                setTransform(matrix)
                            }

                            manager.openCamera(
                                backId,
                                object : CameraDevice.StateCallback() {
                                    override fun onOpened(camera: CameraDevice) {
                                        cameraDevice = camera
                                        val surface = AndroidSurface(st)
                                        val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                            addTarget(surface)
                                        }
                                        @Suppress("DEPRECATION")
                                        camera.createCaptureSession(
                                            listOf(surface),
                                            object : CameraCaptureSession.StateCallback() {
                                                override fun onConfigured(session: CameraCaptureSession) {
                                                    captureSession = session
                                                    runCatching { session.setRepeatingRequest(req.build(), null, null) }
                                                }
                                                override fun onConfigureFailed(session: CameraCaptureSession) = Unit
                                            },
                                            null,
                                        )
                                    }

                                    override fun onDisconnected(camera: CameraDevice) {
                                        camera.close()
                                    }

                                    override fun onError(camera: CameraDevice, error: Int) {
                                        camera.close()
                                    }
                                },
                                null,
                            )
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        runCatching { captureSession?.close() }
                        runCatching { cameraDevice?.close() }
                        return true
                    }
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
    )
}
