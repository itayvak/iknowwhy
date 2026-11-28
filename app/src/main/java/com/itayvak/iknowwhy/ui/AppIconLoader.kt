package com.itayvak.iknowwhy.ui

import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads app icons on demand (only for rows that are actually shown) and keeps them in memory,
 * so the app list can appear as soon as the labels are known.
 */
class AppIconLoader(private val packageManager: PackageManager, private val iconSizePx: Int) {

    private val cache = LruCache<String, ImageBitmap>(MAX_CACHED)

    fun cached(packageName: String): ImageBitmap? = cache.get(packageName)

    suspend fun load(packageName: String): ImageBitmap? = cached(packageName)
        ?: withContext(Dispatchers.IO) {
            try {
                packageManager.getApplicationIcon(packageName)
                    .toBitmap(iconSizePx, iconSizePx)
                    .asImageBitmap()
                    .also { cache.put(packageName, it) }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }

    private companion object {
        const val MAX_CACHED = 300
    }
}

/** Icon that fills in once loaded; reserves its space meanwhile so rows don't jump. */
@Composable
fun AppIcon(packageName: String, loader: AppIconLoader, size: Dp, modifier: Modifier = Modifier) {
    val icon by produceState(loader.cached(packageName), packageName) {
        if (value == null) value = loader.load(packageName)
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = modifier.size(size))
    } else {
        Box(modifier.size(size))
    }
}
