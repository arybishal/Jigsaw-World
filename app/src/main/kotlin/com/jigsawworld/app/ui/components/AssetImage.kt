package com.jigsawworld.app.ui.components

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decodes a bundled asset image at a reduced size for cards and tiles.
 * Decoding runs off the main thread (RULES.md engineering rule 8).
 */
@Composable
fun rememberAssetImage(path: String, targetWidth: Int = 480): ImageBitmap? {
    val assets = LocalContext.current.assets
    return produceState<ImageBitmap?>(initialValue = null, key1 = path, key2 = targetWidth) {
        value = withContext(Dispatchers.IO) { decodeSampled(assets, path, targetWidth) }
    }.value
}

private fun decodeSampled(assets: AssetManager, path: String, targetWidth: Int): ImageBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        val bitmap = assets.open(path).use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        bitmap.asImageBitmap()
    } catch (error: Exception) {
        null
    }
}
