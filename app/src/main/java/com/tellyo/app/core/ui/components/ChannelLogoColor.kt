package com.tellyo.app.core.ui.components

/** Quantized color voting ignores transparent padding, white lettering and black backplates. */
internal fun dominantLogoRgb(pixels: IntArray): Int? {
    val weights = FloatArray(4096)
    val red = LongArray(4096)
    val green = LongArray(4096)
    val blue = LongArray(4096)
    val counts = IntArray(4096)
    for (pixel in pixels) {
        val alpha = pixel ushr 24
        if (alpha < 128) continue
        val r = (pixel ushr 16) and 255
        val g = (pixel ushr 8) and 255
        val b = pixel and 255
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        if (max < 45 || max - min < 30) continue
        val saturation = (max - min).toFloat() / max
        if (saturation < 0.2f) continue
        val bucket = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
        weights[bucket] += saturation * (alpha / 255f)
        red[bucket] += r
        green[bucket] += g
        blue[bucket] += b
        counts[bucket]++
    }
    val winner = weights.indices.maxByOrNull { weights[it] } ?: return null
    val count = counts[winner]
    if (count == 0) return null
    return (0xFF shl 24) or ((red[winner] / count).toInt() shl 16) or
        ((green[winner] / count).toInt() shl 8) or (blue[winner] / count).toInt()
}
