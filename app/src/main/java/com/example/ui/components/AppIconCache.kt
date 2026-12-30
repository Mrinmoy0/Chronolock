package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared thread-safe LruCache for app icons decoded off the main thread at bounded size (84x84).
 * Prevents main-thread PackageManager IPC and Bitmap allocations while scrolling app lists.
 */
object AppIconCache {
    private const val MAX_ICON_PX = 84
    private val cache = object : LruCache<String, ImageBitmap>(140) {}

    fun get(packageName: String): ImageBitmap? = synchronized(cache) { cache.get(packageName) }

    fun put(packageName: String, image: ImageBitmap) {
        synchronized(cache) { cache.put(packageName, image) }
    }

    internal fun drawableToScaledImageBitmap(drawable: Drawable): ImageBitmap? {
        return runCatching {
            val rawBitmap = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val bmp = drawable.bitmap
                if (bmp.width <= MAX_ICON_PX && bmp.height <= MAX_ICON_PX) {
                    bmp
                } else {
                    bmp.scale(MAX_ICON_PX, MAX_ICON_PX)
                }
            } else {
                val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(MAX_ICON_PX) ?: MAX_ICON_PX
                val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(MAX_ICON_PX) ?: MAX_ICON_PX
                val bmp = createBitmap(w, h)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }
            rawBitmap.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun rememberAppIconBitmap(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    val cached = AppIconCache.get(packageName)
    val icon by produceState(initialValue = cached, key1 = packageName) {
        if (value == null && packageName.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                AppIconCache.get(packageName) ?: runCatching {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    AppIconCache.drawableToScaledImageBitmap(drawable)?.also {
                        AppIconCache.put(packageName, it)
                    }
                }.getOrNull()
            }
        }
    }
    return icon
}
