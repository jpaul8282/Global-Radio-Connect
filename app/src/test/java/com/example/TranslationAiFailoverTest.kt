package com.example

import com.example.data.repository.FALLBACK_MODEL_NAME
import com.example.data.repository.PRIMARY_MODEL_NAME
import com.example.data.repository.isTransientAiFailure
import com.example.data.repository.isTransientServerMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationAiFailoverTest {

    @Test
    fun `model constants match approved hydrogen to flash-lite failover pair`() {
        assertEquals("gemini-4-hydrogen", PRIMARY_MODEL_NAME)
        assertEquals("gemini-3.5-flash-lite", FALLBACK_MODEL_NAME)
    }

    @Test
    fun `isTransientServerMessage returns true for transient HTTP codes and overload phrases`() {
        assertTrue(isTransientServerMessage("HTTP 429 Too Many Requests"))
        assertTrue(isTransientServerMessage("HTTP 503 Service Unavailable"))
        assertTrue(isTransientServerMessage("HTTP 504 Deadline Exceeded"))
        assertTrue(isTransientServerMessage("Model overloaded due to high demand"))
        assertTrue(isTransientServerMessage("RESOURCE_EXHAUSTED: quota hit"))
    }

    @Test
    fun `isTransientServerMessage returns false for client errors and app check failures`() {
        assertFalse(isTransientServerMessage("HTTP 400 Invalid thinking level"))
        assertFalse(isTransientServerMessage("HTTP 401 Unauthorized"))
        assertFalse(isTransientServerMessage("HTTP 403 Forbidden"))
        assertFalse(isTransientServerMessage("App Check token invalid"))
        assertFalse(isTransientServerMessage("Unexpected empty response"))
        assertFalse(isTransientServerMessage(null))
    }

    @Test
    fun `isTransientAiFailure returns false for generic non-AI exceptions`() {
        assertFalse(isTransientAiFailure(IllegalArgumentException("Empty input")))
        assertFalse(isTransientAiFailure(IllegalStateException("HTTP 503 Service Unavailable")))
    }
}
