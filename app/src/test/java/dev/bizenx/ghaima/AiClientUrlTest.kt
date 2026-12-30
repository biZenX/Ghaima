/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import dev.bizenx.ghaima.weather.ai.AiClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiClientUrlTest {
    @Test
    fun acceptsHttpsAndLocalhostHttpOnly() {
        assertTrue(AiClient.isSafeBaseUrl("https://api.openai.com/v1"))
        assertTrue(AiClient.isSafeBaseUrl("https://openrouter.ai/api/v1"))
        assertTrue(AiClient.isSafeBaseUrl("http://localhost:11434/v1"))
        assertTrue(AiClient.isSafeBaseUrl("http://127.0.0.1:8080/v1"))
        assertTrue(AiClient.isSafeBaseUrl("http://[::1]:11434/v1"))

        assertFalse(AiClient.isSafeBaseUrl("http://api.openai.com/v1"))
        assertFalse(AiClient.isSafeBaseUrl("http://example.com/v1"))
        assertFalse(AiClient.isSafeBaseUrl("file:///etc/passwd"))
        assertFalse(AiClient.isSafeBaseUrl("not-a-url"))
        assertFalse(AiClient.isSafeBaseUrl(""))
    }
}
