/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * The accessibility matrix the spec asks for: one sample glass card over five backgrounds, repeated
 * for each of the six states, so a regression in any combination is visible in one picture instead of
 * being found on a device.
 *
 * It is a preview-only file: nothing here is used by the app at runtime.
 */

/** The five backgrounds the card has to survive, from the spec. */
private enum class MatrixBackground(val label: String, val brush: Brush) {
    BRIGHT_PHOTO("bright white photo", Brush.verticalGradient(listOf(Color(0xFFF7F7F7), Color(0xFFE3E6EA)))),
    DARK_PHOTO("dark photo", Brush.verticalGradient(listOf(Color(0xFF101216), Color(0xFF23262B)))),
    BLACK_TEXT("black body text", Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF)))),
    SATURATED("saturated image", Brush.verticalGradient(listOf(Color(0xFF00C2A8), Color(0xFFFF4D6D)))),
    BRAND("brand colour", Brush.verticalGradient(listOf(Color(0xFF14609F), Color(0xFF0C3C66)))),
}

private fun matrixState(name: String, tint: Float, reduceTransparency: Boolean, increaseContrast: Boolean, dark: Boolean) =
    Triple(
        name,
        GlassAccessibilityState(
            tint = tint,
            reduceTransparency = reduceTransparency,
            increaseContrast = increaseContrast,
            reduceMotion = false,
            cardStyle = GlassCardStyle.LIQUID_GLASS,
        ),
        dark,
    )

private val MatrixStates = listOf(
    matrixState("default light", tint = 0.5f, reduceTransparency = false, increaseContrast = false, dark = false),
    matrixState("clear end", tint = 1f, reduceTransparency = false, increaseContrast = false, dark = false),
    matrixState("tinted end", tint = 0f, reduceTransparency = false, increaseContrast = false, dark = false),
    matrixState("reduce transparency", tint = 0.5f, reduceTransparency = true, increaseContrast = false, dark = false),
    matrixState("increase contrast", tint = 0.5f, reduceTransparency = false, increaseContrast = true, dark = false),
    matrixState("dark mode", tint = 0.5f, reduceTransparency = false, increaseContrast = false, dark = true),
)

@Composable
private fun MatrixRow(name: String, state: GlassAccessibilityState, dark: Boolean) {
    val hazeState = rememberHazeState()
    val text = if (state.transparencyAllowed) Color.White else GlassContrast.OpaqueText
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            color = if (dark) Color.White else Color.Black,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MatrixBackground.entries.forEach { background ->
                CompositionLocalProvider(LocalGlassState provides state) {
                    Box(
                        Modifier
                            .width(150.dp)
                            .height(96.dp)
                            .background(background.brush)
                            .hazeSource(hazeState),
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                                .liquidGlass(
                                    hazeState = hazeState,
                                    variant = if (state.tint > 0.66f) GlassVariant.Clear else GlassVariant.Regular,
                                    state = state,
                                    shape = RoundedCornerShape(20.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column {
                                Text("القاهرة", style = MaterialTheme.typography.labelMedium, color = text)
                                Text("19°", style = MaterialTheme.typography.titleLarge, color = text)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Matrix(stateIndex: Int) {
    val (name, state, dark) = MatrixStates[stateIndex]
    Box(
        Modifier
            .fillMaxSize()
            .background(if (dark) Color(0xFF000000) else Color(0xFFF2F4F7))
            .padding(12.dp),
    ) {
        MatrixRow(name = name, state = state, dark = dark)
    }
}

@Preview(name = "1 default light", widthDp = 820, heightDp = 160, showBackground = true)
@Composable
private fun MatrixDefaultLight() = Matrix(0)

@Preview(name = "2 clear end", widthDp = 820, heightDp = 160, showBackground = true)
@Composable
private fun MatrixClearEnd() = Matrix(1)

@Preview(name = "3 tinted end", widthDp = 820, heightDp = 160, showBackground = true)
@Composable
private fun MatrixTintedEnd() = Matrix(2)

@Preview(name = "4 reduce transparency", widthDp = 820, heightDp = 160, showBackground = true)
@Composable
private fun MatrixReduceTransparency() = Matrix(3)

@Preview(name = "5 increase contrast", widthDp = 820, heightDp = 160, showBackground = true)
@Composable
private fun MatrixIncreaseContrast() = Matrix(4)

@Preview(name = "6 dark mode", widthDp = 820, heightDp = 160, showBackground = true)
@Composable
private fun MatrixDarkMode() = Matrix(5)
