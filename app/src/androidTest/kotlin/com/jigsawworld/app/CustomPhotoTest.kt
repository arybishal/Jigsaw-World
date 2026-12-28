package com.jigsawworld.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jigsawworld.app.data.photo.CustomPuzzle
import com.jigsawworld.app.data.photo.CustomPuzzleStore
import com.jigsawworld.app.data.photo.PhotoCropper
import com.jigsawworld.app.data.photo.PhotoImportError
import com.jigsawworld.app.data.photo.PhotoImportResult
import com.jigsawworld.app.data.photo.PhotoImporter
import java.io.File
import java.io.FileInputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Device checks for photo import, cropping, private storage and deletion. */
@RunWith(AndroidJUnit4::class)
class CustomPhotoTest {

    private lateinit var workDirectory: File
    private lateinit var photosDirectory: File

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        workDirectory = File(context.cacheDir, "photo-test-${System.nanoTime()}").apply { mkdirs() }
        photosDirectory = File(workDirectory, "custom").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        workDirectory.deleteRecursively()
    }

    private fun writePhoto(width: Int, height: Int): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(80, 140, 200))
        val file = File(workDirectory, "source-$width-$height.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        return file
    }

    private fun import(file: File, id: String): PhotoImportResult {
        val importer = PhotoImporter(photosDirectory)
        return importer.import({ FileInputStream(file) }, id)
    }

    @Test
    fun importWritesCroppedImageAndThumbnail() {
        val source = writePhoto(1600, 1200)
        val result = import(source, "puzzle-a")
        assertTrue("import failed: $result", result is PhotoImportResult.Success)
        val success = result as PhotoImportResult.Success
        assertEquals(1440, success.width)
        assertEquals(1080, success.height)

        val image = File(photosDirectory, success.imageFileName)
        val thumbnail = File(photosDirectory, success.thumbnailFileName)
        assertTrue(image.isFile)
        assertTrue(thumbnail.isFile)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(image.path, bounds)
        assertEquals(1440, bounds.outWidth)
        assertEquals(1080, bounds.outHeight)

        val thumbnailBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(thumbnail.path, thumbnailBounds)
        assertEquals(PhotoCropper.THUMBNAIL_WIDTH, thumbnailBounds.outWidth)
        assertEquals(PhotoCropper.THUMBNAIL_HEIGHT, thumbnailBounds.outHeight)
    }

    @Test
    fun tinyPhotoIsRejectedWithoutWritingFiles() {
        val source = writePhoto(200, 160)
        val result = import(source, "puzzle-b")
        assertEquals(PhotoImportResult.Failure(PhotoImportError.TOO_SMALL), result)
        assertFalse(File(photosDirectory, "puzzle-b.jpg").exists())
    }

    @Test
    fun storeAddsListsMarksPlayedAndDeletesFiles() {
        val source = writePhoto(1200, 900)
        val imported = import(source, "puzzle-c") as PhotoImportResult.Success
        val store = CustomPuzzleStore(photosDirectory)
        val puzzle = CustomPuzzle(
            id = "puzzle-c",
            displayName = "My photo 1",
            imageFileName = imported.imageFileName,
            thumbnailFileName = imported.thumbnailFileName,
            rows = 6,
            columns = 6,
            createdAtEpochMillis = 1_700_000_000_000L,
            lastPlayedAtEpochMillis = null,
        )
        assertTrue(store.add(puzzle))
        assertEquals(1, store.list().size)

        assertTrue(store.markPlayed("puzzle-c", 1_700_000_100_000L))
        assertNotNull(store.record("puzzle-c")?.lastPlayedAtEpochMillis)
        assertEquals(36, store.record("puzzle-c")?.pieceCount)

        assertTrue(store.delete("puzzle-c"))
        assertTrue(store.list().isEmpty())
        assertFalse(File(photosDirectory, imported.imageFileName).exists())
        assertFalse(File(photosDirectory, imported.thumbnailFileName).exists())
    }
}
