package com.tellyo.app.core.ui.components

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import com.tellyo.app.core.ui.theme.LocalTellyoAmbientChannelColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ambientColorCache = LruCache<Any, Color>(80)
private val neutralAmbient = Color(0xFF8B9BAD)

/** Uses the same remote artwork and bundled fallback as ChannelLogo, off the UI thread. */
@Composable
fun rememberChannelAmbientColor(logoKey: String, logoUrl: String?): Color? {
    if (!LocalTellyoAmbientChannelColors.current) return null
    val fallback = bundledChannelLogo(logoKey)
    val source = logoUrl?.takeIf { it.isNotBlank() } ?: fallback ?: return neutralAmbient
    // Re-entering the viewport should not launch work or flash a neutral card.
    ambientColorCache.get(source)?.let { return it }
    val context = LocalContext.current
    val color by produceState<Color?>(null, source, fallback) {
        value = null
        value = withContext(Dispatchers.IO) {
            suspend fun load(model: Any): Color? {
                ambientColorCache.get(model)?.let { return it }
                return try {
                    val drawable = context.imageLoader.execute(
                        ImageRequest.Builder(context).data(model).size(64)
                            .allowHardware(false).build(),
                    ).drawable ?: return null
                    val bitmap = drawable.toBitmap(width = 64, height = 64)
                    val pixels = IntArray(64 * 64)
                    bitmap.getPixels(pixels, 0, 64, 0, 0, 64, 64)
                    val result = dominantLogoRgb(pixels)?.let { Color(it) } ?: neutralAmbient
                    ambientColorCache.put(model, result)
                    result
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null // A failed image must never interrupt channel browsing.
                }
            }
            load(source) ?: fallback?.takeIf { it != source }?.let { load(it) } ?: neutralAmbient
        }
    }
    return color
}

/** Draw before text; the stronger wash follows focus without loading the image again. */
fun Modifier.channelAmbient(
    color: Color?,
    highlighted: Boolean,
    logoOnRight: Boolean = true,
): Modifier = if (color == null) this else drawWithCache {
    val glow = Brush.radialGradient(
        colors = listOf(color.copy(alpha = if (highlighted) 0.46f else 0.24f), Color.Transparent),
        center = Offset(size.width * if (logoOnRight) 0.85f else 0.12f, size.height * 0.18f),
        radius = size.width * 0.95f,
    )
    onDrawBehind { drawRect(glow) }
}
