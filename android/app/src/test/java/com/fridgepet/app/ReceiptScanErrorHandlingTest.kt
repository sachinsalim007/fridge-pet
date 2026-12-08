package com.fridgepet.app

import com.fridgepet.app.data.local.ApiKeyStorage
import com.fridgepet.app.data.remote.DemoFallbackAiService
import com.fridgepet.app.data.remote.DirectGeminiClient
import com.fridgepet.app.data.remote.FirebaseAiClient
import com.fridgepet.app.data.remote.ReceiptScanException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ReceiptScanErrorHandlingTest {

    @Test
    fun `firebase client throws user-friendly error instead of demo receipt when unconfigured`() = runBlocking {
        val client = FirebaseAiClient(baseUrl = "")
        try {
            client.parseReceipt(
                imageBase64 = "ZmFrZV9pbWFnZQ==",
                mimeType = "image/jpeg",
                scanMode = "receipt",
            )
            fail("Expected ReceiptScanException when backend is unconfigured")
        } catch (ex: ReceiptScanException) {
            val msg = ex.message.orEmpty()
            assertTrue(msg.isNotBlank())
            assertNoTechnicalJargon(msg)
        }
    }

    @Test
    fun `direct gemini client throws user-friendly error instead of demo receipt when key is blank`() = runBlocking {
        val client = DirectGeminiClient()
        try {
            client.parseReceipt(
                imageBase64 = "ZmFrZV9pbWFnZQ==",
                mimeType = "image/jpeg",
                scanMode = "fridge",
                apiKey = "",
            )
            fail("Expected ReceiptScanException when key is blank")
        } catch (ex: ReceiptScanException) {
            val msg = ex.message.orEmpty()
            assertTrue(msg.isNotBlank())
            assertNoTechnicalJargon(msg)
        }
    }

    @Test
    fun `demo fallback service still returns sample receipts for sample preview`() = runBlocking {
        val receipt = DemoFallbackAiService.parseReceipt("", "image/jpeg", "receipt")
        assertTrue(receipt.isDemoFallback)
        assertEquals("Carrefour UAE (Demo)", receipt.merchantName)
        assertTrue(receipt.items.isNotEmpty())

        val fridge = DemoFallbackAiService.parseReceipt("", "image/jpeg", "fridge")
        assertTrue(fridge.isDemoFallback)
        assertEquals("Fridge Photo (Demo)", fridge.merchantName)
        assertTrue(fridge.items.isNotEmpty())
    }

    @Test
    fun `api key validation accepts AIza and AQ Gemini keys`() {
        assertTrue(ApiKeyStorage.isKeyValid("AIzaSyDummyKeyForUnitTesting1234567890"))
        assertTrue(ApiKeyStorage.isKeyValid("AQ.DummyKeyForUnitTesting12345678901234567890"))
        assertFalse(ApiKeyStorage.isKeyValid(""))
        assertFalse(ApiKeyStorage.isKeyValid("short"))
    }

    private fun assertNoTechnicalJargon(message: String) {
        val lower = message.lowercase()
        val forbidden = listOf("api", "key", "firebase", "buildconfig", "http", "json", "exception", "null")
        forbidden.forEach { term ->
            assertFalse("User-facing message should not mention '$term': $message", lower.contains(term))
        }
    }
}
