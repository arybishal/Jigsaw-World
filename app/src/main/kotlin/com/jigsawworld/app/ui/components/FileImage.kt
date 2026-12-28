package com.jigsawworld.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads a small image from app-private storage off the main thread. */
@Composable
fun rememberFileImage(file: File, targetWidth: Int = 480): ImageBitmap? {
    return produceState<ImageBitmap?>(
        initialValue = null,
        key1 = file.path,
        key2 = file.lastModified(),
    ) {
        value = withContext(Dispatchers.IO) {
            try {
                if (!file.isFile) return@withContext null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                if (bounds.outWidth <= 0) return@withContext null
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
            } catch (error: Exception) {
                null
            }
        }
    }.value
}
