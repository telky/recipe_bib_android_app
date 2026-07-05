package com.rezeptbibliothek.app.data.local.converter

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun `fromTimestamp converts epoch millis to Instant`() {
        val epochMillis = 1705312200000L // 2024-01-15T10:30:00Z
        val expected = Instant.ofEpochMilli(epochMillis)
        assertEquals(expected, converters.fromTimestamp(epochMillis))
    }

    @Test
    fun `fromTimestamp returns null for null input`() {
        assertNull(converters.fromTimestamp(null))
    }

    @Test
    fun `instantToTimestamp converts Instant to epoch millis`() {
        val instant = Instant.parse("2024-01-15T10:30:00Z")
        val expected = instant.toEpochMilli()
        assertEquals(expected, converters.instantToTimestamp(instant))
    }

    @Test
    fun `instantToTimestamp returns null for null input`() {
        assertNull(converters.instantToTimestamp(null))
    }

    @Test
    fun `round-trip conversion preserves millisecond precision`() {
        val original = Instant.parse("2024-06-20T14:30:45.123Z")
        val millis = converters.instantToTimestamp(original)
        val restored = converters.fromTimestamp(millis)
        assertEquals(original, restored)
    }

    @Test
    fun `round-trip conversion for epoch zero`() {
        val epoch = Instant.EPOCH
        val millis = converters.instantToTimestamp(epoch)
        assertEquals(0L, millis)
        val restored = converters.fromTimestamp(millis)
        assertEquals(epoch, restored)
    }
}
