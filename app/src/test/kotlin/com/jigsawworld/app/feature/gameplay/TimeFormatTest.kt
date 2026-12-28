package com.jigsawworld.app.feature.gameplay

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {

    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("00:00", formatElapsed(0L))
        assertEquals("00:09", formatElapsed(9_500L))
        assertEquals("02:14", formatElapsed(134_000L))
    }

    @Test
    fun formatsHours() {
        assertEquals("1:00:00", formatElapsed(3_600_000L))
        assertEquals("2:05:09", formatElapsed(7_509_000L))
    }

    @Test
    fun negativeTimeIsClamped() {
        assertEquals("00:00", formatElapsed(-500L))
    }
}
