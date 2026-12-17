package com.tellyo.app.core.ui.components

import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import com.tellyo.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Only the ten fixed drawable-nodpi PNGs are eligible (~5 MiB together).
// Share the same bitmap across sizes without retaining a view or Activity.
private val logoBitmaps = LruCache<Int, ImageBitmap>(10)

@Composable
internal fun bundledLogoPainter(@DrawableRes id: Int): Painter? = when (id) {
    R.drawable.channel_logo_stvr_jednotka, R.drawable.channel_logo_stvr_dvojka,
    R.drawable.channel_logo_stvr_24, R.drawable.channel_logo_stvr_sport -> painterResource(id)
    else -> key(id) {
        val resources = LocalContext.current.resources
        val bitmap = logoBitmaps.get(id) ?: produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                ImageBitmap.imageResource(resources, id).also {
                    it.prepareToDraw()
                    logoBitmaps.put(id, it)
                }
            }
        }.value
        remember(bitmap) { bitmap?.let { BitmapPainter(it) } }
    }
}

/** Bundled broadcaster artwork, available without a network request or catalogue update. */
@DrawableRes
internal fun bundledChannelLogo(logoKey: String): Int? = when (logoKey) {
    "stvr" -> R.drawable.channel_logo_stvr_jednotka
    "dvojka" -> R.drawable.channel_logo_stvr_dvojka
    "24" -> R.drawable.channel_logo_stvr_24
    "sport" -> R.drawable.channel_logo_stvr_sport
    "joj" -> R.drawable.channel_logo_joj
    "joj-plus" -> R.drawable.channel_logo_joj_plus
    "joj-krimi" -> R.drawable.channel_logo_joj_krimi
    "joj-24" -> R.drawable.channel_logo_joj_24
    "markiza" -> R.drawable.channel_logo_markiza
    "markiza-doma" -> R.drawable.channel_logo_markiza_doma
    "markiza-dajto" -> R.drawable.channel_logo_markiza_dajto
    "markiza-krimi" -> R.drawable.channel_logo_markiza_krimi
    "markiza-klasik" -> R.drawable.channel_logo_markiza_klasik
    "ta3" -> R.drawable.channel_logo_ta3
    else -> null
}
