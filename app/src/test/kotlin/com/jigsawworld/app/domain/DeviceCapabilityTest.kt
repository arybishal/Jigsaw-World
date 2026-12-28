package com.jigsawworld.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCapabilityTest {

    @Test
    fun lowMemoryDeviceStopsAt144() {
        assertEquals(144, DeviceCapability.maxPieceCount(128))
        assertEquals(listOf(9, 16, 36, 64, 100, 144), DeviceCapability.presets(128))
    }

    @Test
    fun largeMemoryDeviceOffers256() {
        assertEquals(256, DeviceCapability.maxPieceCount(256))
        assertTrue(DeviceCapability.presets(256).contains(256))
    }

    @Test
    fun midMemoryDeviceHasNo256() {
        assertFalse(DeviceCapability.presets(192).contains(256))
        assertEquals(7, DeviceCapability.presets(512).size)
    }
}
