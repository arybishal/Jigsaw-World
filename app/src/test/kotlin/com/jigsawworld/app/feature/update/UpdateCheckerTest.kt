package com.jigsawworld.app.feature.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun newerVersionWins() {
        assertTrue(UpdateChecker.compareVersions("1.1.0", "1.0.0") > 0)
        assertTrue(UpdateChecker.compareVersions("1.10.0", "1.9.9") > 0)
        assertTrue(UpdateChecker.compareVersions("2.0.0", "1.99.99") > 0)
    }

    @Test
    fun equalAndOlderVersionsDoNotPrompt() {
        assertEquals(0, UpdateChecker.compareVersions("1.1.0", "1.1.0"))
        assertEquals(0, UpdateChecker.compareVersions("1.1", "1.1.0"))
        assertTrue(UpdateChecker.compareVersions("1.0.9", "1.1.0") < 0)
    }
}
