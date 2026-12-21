@file:Suppress("MagicNumber") // HSL color-space math and deterministic gouache paper grain generation.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal data class TintRgb(val r: Float, val g: Float, val b: Float, val a: Float)

internal fun buildGouacheGrain(w: Int, h: Int): ImageBitmap {
    val pixels = IntArray(w * h)
    for (i in pixels.indices) {
        val n = (((i * 1973 + 9277) * 1103515245 + 12345) ushr 16 and 0x7fff) / 32768f
        val v = (108f + (n - 0.5f) * 90f).roundToInt()
        val warm = if (n > 0.5f) 6 else -4
        val r = (v + warm).coerceIn(0, 255)
        val g = v.coerceIn(0, 255)
        val b = (v - warm).coerceIn(0, 255)
        pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

internal fun wrapHue(value: Float): Float = ((value % 1f) + 1f) % 1f

internal fun momentLumMult(moment: BcMoment): Float = when (moment) {
    BcMoment.Morning -> 1.03f
    BcMoment.Day -> 1f
    BcMoment.Evening -> 0.94f
}

internal fun blendTintArgb(alpha: Int, rgb: Int, tint: TintRgb): Int {
    val inv = 1f - tint.a
    val r = (((rgb shr 16) and 0xFF) * inv + tint.r * tint.a).roundToInt().coerceIn(0, 255)
    val g = (((rgb shr 8) and 0xFF) * inv + tint.g * tint.a).roundToInt().coerceIn(0, 255)
    val b = ((rgb and 0xFF) * inv + tint.b * tint.a).roundToInt().coerceIn(0, 255)
    return (alpha shl 24) or (r shl 16) or (g shl 8) or b
}

internal fun rgbToHsl(rInt: Int, gInt: Int, bInt: Int, out: FloatArray) {
    val r = rInt / 255f
    val g = gInt / 255f
    val b = bInt / 255f
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val l = (mx + mn) * 0.5f
    var h = 0f
    var s = 0f
    if (mx != mn) {
        val d = mx - mn
        s = if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
        h = when (mx) {
            r -> (g - b) / d + (if (g < b) 6f else 0f)
            g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        } / 6f
    }
    out[0] = h
    out[1] = s
    out[2] = l
}

internal fun hslToArgb(h: Float, s: Float, l: Float): Int {
    if (s == 0f) {
        val v = (l * 255f).roundToInt().coerceIn(0, 255)
        return (v shl 16) or (v shl 8) or v
    }
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    val r = (hueToRgb(p, q, h + 1f / 3f) * 255f).roundToInt().coerceIn(0, 255)
    val g = (hueToRgb(p, q, h) * 255f).roundToInt().coerceIn(0, 255)
    val b = (hueToRgb(p, q, h - 1f / 3f) * 255f).roundToInt().coerceIn(0, 255)
    return (r shl 16) or (g shl 8) or b
}

private fun hueToRgb(p: Float, q: Float, rawT: Float): Float {
    var t = rawT
    if (t < 0f) t += 1f
    if (t > 1f) t -= 1f
    return when {
        t < 1f / 6f -> p + (q - p) * 6f * t
        t < 0.5f -> q
        t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
        else -> p
    }
}
