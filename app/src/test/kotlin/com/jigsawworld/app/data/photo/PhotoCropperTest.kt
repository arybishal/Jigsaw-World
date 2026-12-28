package com.jigsawworld.app.data.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoCropperTest {

    @Test
    fun exactFourByThreeImageKeepsEveryPixel() {
        val crop = PhotoCropper.centerCropRect(1600, 1200)
        assertEquals(0, crop.left)
        assertEquals(0, crop.top)
        assertEquals(1600, crop.width)
        assertEquals(1200, crop.height)
    }

    @Test
    fun squareImageKeepsFullWidthAndCropsTopAndBottom() {
        val crop = PhotoCropper.centerCropRect(1200, 1200)
        assertEquals(0, crop.left)
        assertEquals(150, crop.top)
        assertEquals(1200, crop.width)
        assertEquals(900, crop.height)
    }

    @Test
    fun tallImageKeepsFullHeightAndCropsSides() {
        val crop = PhotoCropper.centerCropRect(1200, 1600)
        assertEquals(1200, crop.width)
        assertEquals(900, crop.height)
        assertEquals(0, crop.left)
        assertEquals(350, crop.top)
    }

    @Test
    fun wideImageCropsSides() {
        val crop = PhotoCropper.centerCropRect(2000, 1000)
        assertEquals(1333, crop.width)
        assertEquals(1000, crop.height)
        assertEquals(333, crop.left)
    }

    @Test
    fun largeImageScalesDownToTheWorkingSize() {
        val size = PhotoCropper.fitWithin(1600, 1200)
        assertEquals(1440, size.width)
        assertEquals(1080, size.height)
    }

    @Test
    fun smallImageIsNotUpscaled() {
        val size = PhotoCropper.fitWithin(800, 600)
        assertEquals(800, size.width)
        assertEquals(600, size.height)
    }

    @Test
    fun sizeCheckRejectsTinyPhotos() {
        assertTrue(PhotoCropper.isBigEnough(320, 320))
        assertTrue(PhotoCropper.isBigEnough(4000, 320))
        assertFalse(PhotoCropper.isBigEnough(319, 900))
        assertFalse(PhotoCropper.isBigEnough(0, 900))
    }

    @Test
    fun sampleSizeKeepsTheDecodedBitmapBounded() {
        assertEquals(1, PhotoCropper.sampleSize(2000, 1500))
        assertEquals(2, PhotoCropper.sampleSize(4000, 3000))
        assertEquals(4, PhotoCropper.sampleSize(8000, 6000))
    }
}
