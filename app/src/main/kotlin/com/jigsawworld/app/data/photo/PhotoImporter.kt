package com.jigsawworld.app.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max

enum class PhotoImportError { UNSUPPORTED, TOO_SMALL, DECODE_FAILED, STORAGE_FAILED }

sealed interface PhotoImportResult {
    data class Success(
        val imageFileName: String,
        val thumbnailFileName: String,
        val width: Int,
        val height: Int,
    ) : PhotoImportResult

    data class Failure(val error: PhotoImportError) : PhotoImportResult
}

/**
 * Copies a picked photo into app-private storage as a 4:3 JPEG plus a small
 * thumbnail. The photo is never uploaded and no broad storage permission is used.
 * All methods block, so callers must use a background dispatcher.
 */
class PhotoImporter(private val directory: File) {

    fun import(context: Context, uri: Uri, puzzleId: String): PhotoImportResult =
        import({ context.contentResolver.openInputStream(uri) }, puzzleId)

    /** Opens the source through a stream factory so tests can pass a file. */
    fun import(openStream: () -> InputStream?, puzzleId: String): PhotoImportResult {
        var bitmap: Bitmap? = null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = openStream()
                ?: return PhotoImportResult.Failure(PhotoImportError.DECODE_FAILED)
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return PhotoImportResult.Failure(PhotoImportError.UNSUPPORTED)
            }

            val orientation = readOrientation(openStream)
            val rotated = orientation == 90 || orientation == 270
            val rawWidth = if (rotated) bounds.outHeight else bounds.outWidth
            val rawHeight = if (rotated) bounds.outWidth else bounds.outHeight
            if (!PhotoCropper.isBigEnough(rawWidth, rawHeight)) {
                return PhotoImportResult.Failure(PhotoImportError.TOO_SMALL)
            }

            val options = BitmapFactory.Options().apply {
                inSampleSize = PhotoCropper.sampleSize(bounds.outWidth, bounds.outHeight)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            bitmap = openStream()?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return PhotoImportResult.Failure(PhotoImportError.DECODE_FAILED)

            val upright = applyOrientation(bitmap, orientation)
            val crop = PhotoCropper.centerCropRect(upright.width, upright.height)
            val cropped = Bitmap.createBitmap(upright, crop.left, crop.top, crop.width, crop.height)
            val target = PhotoCropper.fitWithin(cropped.width, cropped.height)
            val scaled = if (cropped.width == target.width && cropped.height == target.height) {
                cropped
            } else {
                Bitmap.createScaledBitmap(cropped, target.width, target.height, true)
            }
            val thumbnail = Bitmap.createScaledBitmap(
                scaled,
                PhotoCropper.THUMBNAIL_WIDTH,
                PhotoCropper.THUMBNAIL_HEIGHT,
                true,
            )

            if (!directory.exists() && !directory.mkdirs()) {
                return PhotoImportResult.Failure(PhotoImportError.STORAGE_FAILED)
            }
            val imageName = "$puzzleId.jpg"
            val thumbnailName = "$puzzleId-thumb.jpg"
            writeJpeg(scaled, File(directory, imageName), quality = 88)
            writeJpeg(thumbnail, File(directory, thumbnailName), quality = 80)
            if (thumbnail !== scaled) thumbnail.recycle()
            return PhotoImportResult.Success(
                imageFileName = imageName,
                thumbnailFileName = thumbnailName,
                width = scaled.width,
                height = scaled.height,
            )
        } catch (error: OutOfMemoryError) {
            return PhotoImportResult.Failure(PhotoImportError.DECODE_FAILED)
        } catch (error: Exception) {
            return PhotoImportResult.Failure(PhotoImportError.DECODE_FAILED)
        } finally {
            bitmap?.recycle()
        }
    }

    private fun readOrientation(openStream: () -> InputStream?): Int = try {
        openStream()?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (error: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (error: Exception) {
            bitmap
        }
    }

    private fun writeJpeg(bitmap: Bitmap, file: File, quality: Int) {
        FileOutputStream(file).use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                throw IllegalStateException("jpeg encode failed")
            }
        }
    }

    companion object {
        /** Largest working size kept in memory while importing. */
        const val MAX_DECODE_SIDE = 2048

        fun max(a: Int, b: Int): Int = max(a, b)
    }
}
