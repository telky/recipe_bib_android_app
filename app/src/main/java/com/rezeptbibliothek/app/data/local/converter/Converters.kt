package com.rezeptbibliothek.app.data.local.converter

import androidx.room.TypeConverter
import java.time.Instant

/**
 * Room type converters for custom types used in entities.
 * Handles Instant ↔ Long (epoch millis) and Difficulty enum ↔ String conversions.
 */
class Converters {

    /**
     * Converts epoch milliseconds (Long) to Instant.
     * Returns null if the input is null.
     */
    @TypeConverter
    fun fromTimestamp(value: Long?): Instant? {
        return value?.let { Instant.ofEpochMilli(it) }
    }

    /**
     * Converts Instant to epoch milliseconds (Long).
     * Returns null if the input is null.
     */
    @TypeConverter
    fun instantToTimestamp(instant: Instant?): Long? {
        return instant?.toEpochMilli()
    }
}
