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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.ui.theme.LocalizedTheme
import dev.bizenx.ghaima.ui.theme.Text
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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

private data class SkyStar(val name: String, val azDeg: Float, val altDeg: Float, val mag: Float)

private val BRIGHT_STARS = listOf(
    SkyStar("Polaris", 0f, 30f, 2.0f),
    SkyStar("Sirius", 155f, 28f, -1.4f),
    SkyStar("Betelgeuse", 142f, 44f, 0.5f),
    SkyStar("Rigel", 148f, 31f, 0.1f),
    SkyStar("Bellatrix", 136f, 42f, 1.6f),
    SkyStar("Saiph", 154f, 34f, 2.0f),
    SkyStar("Vega", 292f, 52f, 0.0f),
    SkyStar("Altair", 256f, 38f, 0.8f),
    SkyStar("Deneb", 312f, 56f, 1.2f),
    SkyStar("Arcturus", 222f, 46f, -0.05f),
    SkyStar("Capella", 64f, 48f, 0.1f),
    SkyStar("Aldebaran", 118f, 39f, 0.9f),
    SkyStar("Antares", 204f, 22f, 1.0f),
    SkyStar("Dubhe", 335f, 42f, 1.8f),
    SkyStar("Merak", 342f, 37f, 2.3f),
    SkyStar("Caph", 22f, 46f, 2.2f),
    SkyStar("Schedar", 28f, 42f, 2.2f),
)

private val CONSTELLATION_EDGES = listOf(
    "Betelgeuse" to "Bellatrix",
    "Betelgeuse" to "Saiph",
    "Bellatrix" to "Rigel",
    "Rigel" to "Saiph",
    "Vega" to "Deneb",
    "Deneb" to "Altair",
    "Altair" to "Vega",
    "Dubhe" to "Merak",
    "Caph" to "Schedar",
)

@Composable
private fun SkyViewfinderScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    var azimuth by remember { mutableFloatStateOf(160f) }
    var altitude by remember { mutableFloatStateOf(32f) }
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
                val alt = (-Math.toDegrees(orient[1].toDouble()).toFloat()).coerceIn(-45f, 88f)
                azimuth = azimuth + ((az - azimuth + 540f) % 360f - 180f) * 0.18f
                altitude = altitude + (alt - altitude) * 0.18f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (rotationSensor != null) {
            sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sm?.unregisterListener(listener) }
    }

    val viewAz = ((azimuth + manualOffsetAz) % 360f + 360f) % 360f
    val viewAlt = (altitude + manualOffsetAlt).coerceIn(-35f, 85f)

    // Approximate Sun & Moon sky coordinates for current hour
    val hourFrac = remember {
        val c = Calendar.getInstance()
        c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f
    }
    val sunAz = ((hourFrac / 24f) * 360f + 180f) % 360f
    val sunAlt = (sin((hourFrac - 6f) / 12f * PI) * 58.0).toFloat()
    val moonAz = (sunAz + 155f) % 360f
    val moonAlt = (-sunAlt * 0.85f + 18f).coerceIn(-30f, 70f)

    val labelSun = stringResource(R.string.sky_body_sun)
    val labelMoon = stringResource(R.string.sky_body_moon)
    val cardinals = listOf(
        0f to stringResource(R.string.compass_n),
        90f to stringResource(R.string.compass_e),
        180f to stringResource(R.string.compass_s),
        270f to stringResource(R.string.compass_w),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF040814), Color(0xFF0A142D), Color(0xFF142449)),
                ),
            )
            .pointerInput(Unit) {
                detectDragGestures { _, drag ->
                    manualOffsetAz = (manualOffsetAz - drag.x * 0.22f) % 360f
                    manualOffsetAlt = (manualOffsetAlt + drag.y * 0.18f).coerceIn(-60f, 60f)
                }
            },
    ) {
        if (cameraEnabled) {
            Camera2SkyPreview(modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color(0x55040814)))
        }
        Canvas(Modifier.fillMaxSize()) {
            val fovX = 72f
            val fovY = fovX * (size.height / size.width.coerceAtLeast(1f))
            val textPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 12.dp.toPx()
                color = android.graphics.Color.argb(210, 224, 238, 255)
                textAlign = android.graphics.Paint.Align.CENTER
            }

            fun project(az: Float, alt: Float): Offset? {
                val dAz = ((az - viewAz + 540f) % 360f) - 180f
                val dAlt = alt - viewAlt
                if (kotlin.math.abs(dAz) > fovX * 0.75f || kotlin.math.abs(dAlt) > fovY * 0.75f) return null
                val x = size.width / 2f + (dAz / fovX) * size.width
                val y = size.height / 2f - (dAlt / fovY) * size.height
                return Offset(x, y)
            }

            // Horizon line
            val horizonY = size.height / 2f + (viewAlt / fovY) * size.height
            if (horizonY in -20f..(size.height + 20f)) {
                drawLine(
                    color = Color(0x667CC4FF),
                    start = Offset(0f, horizonY),
                    end = Offset(size.width, horizonY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                )
            }

            // Cardinal markers along horizon
            cardinals.forEach { (deg, label) ->
                project(deg, 0f)?.let { pt ->
                    drawCircle(Color(0xFF7CC4FF), 3.dp.toPx(), pt)
                    drawContext.canvas.nativeCanvas.drawText(label, pt.x, pt.y + 18.dp.toPx(), textPaint)
                }
            }

            // Constellation lines
            val starMap = BRIGHT_STARS.associateBy { it.name }
            CONSTELLATION_EDGES.forEach { (aName, bName) ->
                val a = starMap[aName]?.let { project(it.azDeg, it.altDeg) }
                val b = starMap[bName]?.let { project(it.azDeg, it.altDeg) }
                if (a != null && b != null) {
                    drawLine(Color(0x558FB8FF), a, b, strokeWidth = 1.2.dp.toPx())
                }
            }

            // Bright stars
            BRIGHT_STARS.forEach { star ->
                project(star.azDeg, star.altDeg)?.let { pt ->
                    val r = ((2.6f - star.mag * 0.45f).coerceIn(1.8f, 4.4f)).dp.toPx()
                    drawCircle(Color(0x44A8D0FF), r * 2.4f, pt)
                    drawCircle(Color.White, r, pt)
                    drawContext.canvas.nativeCanvas.drawText(star.name, pt.x, pt.y - r - 5.dp.toPx(), textPaint)
                }
            }

            // Sun
            project(sunAz, sunAlt)?.let { pt ->
                drawCircle(Color(0x55FFD166), 28.dp.toPx(), pt)
                drawCircle(Color(0xFFFFD166), 13.dp.toPx(), pt)
                drawContext.canvas.nativeCanvas.drawText(labelSun, pt.x, pt.y + 28.dp.toPx(), textPaint)
            }

            // Moon
            project(moonAz, moonAlt)?.let { pt ->
                drawCircle(Color(0x44C9D6FF), 24.dp.toPx(), pt)
                drawCircle(Color(0xFFEAF0FF), 11.dp.toPx(), pt)
                drawContext.canvas.nativeCanvas.drawText(labelMoon, pt.x, pt.y + 26.dp.toPx(), textPaint)
            }

            // Center crosshair reticle
            val cx = size.width / 2f
            val cy = size.height / 2f
            val arm = 12.dp.toPx()
            drawCircle(Color(0x44FFFFFF), 20.dp.toPx(), Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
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

        // Bottom hint pill
        Surface(
            color = Color(0x88101828),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.sky_viewfinder_hint),
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFD6E3FF),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            )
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
