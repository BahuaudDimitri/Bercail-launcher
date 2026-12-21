@file:Suppress("MagicNumber") // HSL recoloring, albedo equalization, winter snow caps, and gouache paper grain.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.max

internal enum class DepthTone { Mid, Shore, Canopy, Near }

internal data class PondBiomeAssets(
    val ground: ImageBitmap,
    val props: Map<Pair<PondPropKey, DepthTone>, ImageBitmap>,
    val sprites: PondSprites,
    val grain: ImageBitmap
)

private data class PropToneRequest(
    val biome: PondBiomeSpec,
    val moment: BcMoment,
    val weather: BcWeather,
    val depthTone: DepthTone
)

private data class CompanionLight(
    val w: Float,
    val h: Float,
    val biome: PondBiomeSpec,
    val moment: BcMoment,
    val weather: BcWeather
)

@Composable
internal fun rememberPondBiomeAssets(
    ground: BcPondGround,
    moment: BcMoment,
    weather: BcWeather,
    composition: PondComposition,
    rawSprites: PondSprites
): PondBiomeAssets {
    val resources = LocalResources.current
    val grain = remember { buildGouacheGrain(180, 360) }
    val groundBitmap = remember(ground, moment, weather) {
        val biome = biomeSpecFor(ground)
        val raw = decodeBitmap(resources, biome.groundKey.resId)
        recolorGroundBitmap(raw, biome, moment, weather).asImageBitmap()
    }
    val propBitmaps = remember(ground, moment, weather, composition) {
        val biome = biomeSpecFor(ground)
        val pairs = buildSet {
            composition.submerged.forEach { add(it.key to DepthTone.Mid) }
            composition.mid.forEach { add(it.key to DepthTone.Mid) }
            composition.smallProps.forEach { add(it.key to DepthTone.Mid) }
            composition.shore.forEach { add(it.key to DepthTone.Shore) }
            composition.canopyMid.forEach { add(it.key to DepthTone.Canopy) }
            composition.canopyNear.forEach { add(it.key to DepthTone.Near) }
        }
        val decoded = mutableMapOf<PondPropKey, Bitmap>()
        pairs.associateWith { (key, tone) ->
            val src = decoded.getOrPut(key) { decodeBitmap(resources, key.resId) }
            val req = PropToneRequest(biome, moment, weather, tone)
            recolorPropBitmap(src, key.category, req).asImageBitmap()
        }
    }
    val sprites = remember(ground, moment, weather, rawSprites) {
        val biome = biomeSpecFor(ground)
        PondSprites(
            duckIdle = harmonizeCompanion(rawSprites.duckIdle, biome, moment, weather),
            duckPaddle = harmonizeCompanion(rawSprites.duckPaddle, biome, moment, weather),
            duckAwake = harmonizeCompanion(rawSprites.duckAwake, biome, moment, weather),
            duckSleep = harmonizeCompanion(rawSprites.duckSleep, biome, moment, weather),
            frogIdle = harmonizeCompanion(rawSprites.frogIdle, biome, moment, weather),
            frogBlink = harmonizeCompanion(rawSprites.frogBlink, biome, moment, weather),
            frogWave = harmonizeCompanion(rawSprites.frogWave, biome, moment, weather),
            frogSleep = harmonizeCompanion(rawSprites.frogSleep, biome, moment, weather)
        )
    }
    return remember(groundBitmap, propBitmaps, sprites, grain) {
        PondBiomeAssets(groundBitmap, propBitmaps, sprites, grain)
    }
}

private fun decodeBitmap(resources: Resources, resId: Int): Bitmap {
    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
    return BitmapFactory.decodeResource(resources, resId, opts)
        ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
}

private fun recolorGroundBitmap(src: Bitmap, biome: PondBiomeSpec, moment: BcMoment, weather: BcWeather): Bitmap {
    val w = src.width
    val h = src.height
    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    val profile = biome.groundRecolor
    val satMult = profile.sat * if (weather == BcWeather.Rain) 0.80f else 1f
    val lumMult = profile.lum * momentLumMult(moment)
    val tint = TintRgb(profile.tint.red * 255f, profile.tint.green * 255f, profile.tint.blue * 255f, profile.tintAlpha)
    val hsl = FloatArray(3)
    for (i in pixels.indices) {
        val c = pixels[i]
        rgbToHsl((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, hsl)
        val hh = wrapHue(hsl[0] + profile.hueDeg / 360f)
        val ss = (hsl[1] * satMult).coerceIn(0f, 1f)
        val ll = (hsl[2] * lumMult).coerceIn(0.04f, 0.96f)
        pixels[i] = blendTintArgb(0xFF, hslToArgb(hh, ss, ll), tint)
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
}

private fun recolorPropBitmap(src: Bitmap, category: PropCategory, req: PropToneRequest): Bitmap {
    val w = src.width
    val h = src.height
    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    val hsl = FloatArray(3)
    val avgL = averageOpaqueLum(pixels, hsl)
    val albedoShift = (category.targetAlbedoLum - avgL) * 0.45f
    applyPropPixels(pixels, category, req, albedoShift, hsl)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    applyPropOverlays(out, req)
    return if (req.depthTone == DepthTone.Near && w >= 4 && h >= 4) softBlurBitmap(out) else out
}

private fun averageOpaqueLum(pixels: IntArray, hsl: FloatArray): Float {
    var sum = 0f
    var count = 0
    for (c in pixels) {
        if (((c ushr 24) and 0xFF) <= 40) continue
        rgbToHsl((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, hsl)
        sum += hsl[2]
        count++
    }
    return if (count > 0) sum / count else 0.45f
}

private fun applyPropPixels(
    pixels: IntArray,
    category: PropCategory,
    req: PropToneRequest,
    albedoShift: Float,
    hsl: FloatArray
) {
    val profile = req.biome.props.forCategory(category)
    val satMult = profile.sat * if (req.weather == BcWeather.Rain) 0.80f else 1f
    val lumMult = profile.lum * momentLumMult(req.moment)
    val tint = TintRgb(profile.tint.red * 255f, profile.tint.green * 255f, profile.tint.blue * 255f, profile.tintAlpha)
    val snowCapEnabled = req.biome.isSnow && (category == PropCategory.Foliage || category == PropCategory.Stone)
    val snowStart = if (category == PropCategory.Foliage) 0.52f else 0.56f
    for (i in pixels.indices) {
        val c = pixels[i]
        val a = (c ushr 24) and 0xFF
        if (a == 0) continue
        rgbToHsl((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, hsl)
        val baseL = (hsl[2] + albedoShift).coerceIn(0.08f, 0.94f)
        val hh = wrapHue(hsl[0] + profile.hueDeg / 360f)
        val ss = (hsl[1] * satMult).coerceIn(0f, 1f)
        val ll = (baseL * lumMult).coerceIn(0.04f, 0.96f)
        var argb = blendTintArgb(a, hslToArgb(hh, ss, ll), tint)
        if (snowCapEnabled && baseL > snowStart) {
            val cap = (((baseL - snowStart) / (0.86f - snowStart)) * 0.82f).coerceAtMost(0.78f)
            argb = blendTintArgb(a, argb, TintRgb(236f, 244f, 255f, cap))
        }
        pixels[i] = argb
    }
}

private fun applyPropOverlays(target: Bitmap, req: PropToneRequest) {
    val canvas = Canvas(target)
    val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
    val w = target.width.toFloat()
    val h = target.height.toFloat()
    val wash = when {
        !req.biome.isNight && req.weather == BcWeather.Rain -> Color(0xFF2A4A5C).copy(alpha = 0.20f)
        !req.biome.isNight && req.moment == BcMoment.Morning -> Color(0xFFFFD492).copy(alpha = 0.12f)
        !req.biome.isNight && req.moment == BcMoment.Evening -> Color(0xFFC494F0).copy(alpha = 0.16f)
        else -> null
    }
    if (wash != null) {
        paint.color = wash.toArgb()
        canvas.drawRect(0f, 0f, w, h, paint)
    }
    val depthGlaze = when (req.depthTone) {
        DepthTone.Mid -> req.biome.groundMid.copy(alpha = 0.10f)
        DepthTone.Shore -> null
        DepthTone.Canopy -> req.biome.shadow.copy(alpha = 0.16f)
        DepthTone.Near -> req.biome.shadow.copy(alpha = 0.28f)
    }
    if (depthGlaze != null) {
        paint.color = depthGlaze.toArgb()
        canvas.drawRect(0f, 0f, w, h, paint)
    }
}

private fun harmonizeCompanion(
    src: ImageBitmap,
    biome: PondBiomeSpec,
    moment: BcMoment,
    weather: BcWeather
): ImageBitmap {
    val base = src.asAndroidBitmap()
    val w = base.width
    val h = base.height
    val pixels = IntArray(w * h)
    base.getPixels(pixels, 0, w, 0, 0, w, h)
    val outlineBlend = if (biome.isNight || biome.isSnow) 0.55f else 0.38f
    val shadowTint = TintRgb(biome.shadow.red * 255f, biome.shadow.green * 255f, biome.shadow.blue * 255f, outlineBlend)
    val hsl = FloatArray(3)
    for (i in pixels.indices) {
        val c = pixels[i]
        val a = (c ushr 24) and 0xFF
        if (a <= 10) continue
        rgbToHsl((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, hsl)
        if (hsl[2] < 0.30f) {
            pixels[i] = blendTintArgb(a, c, shadowTint)
        }
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    paintCompanionLighting(Canvas(out), CompanionLight(w.toFloat(), h.toFloat(), biome, moment, weather))
    return out.asImageBitmap()
}

private fun paintCompanionLighting(canvas: Canvas, light: CompanionLight) {
    val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
    val tint = if (light.weather == BcWeather.Rain && !light.biome.isNight) {
        Color(0x3D26485A)
    } else {
        light.biome.companionTint
    }
    paint.color = tint.toArgb()
    canvas.drawRect(0f, 0f, light.w, light.h, paint)

    val bounceColor = light.biome.groundMid.copy(alpha = 0.19f).toArgb()
    paint.shader = LinearGradient(0f, light.h * 0.45f, 0f, light.h, 0, bounceColor, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, light.w, light.h, paint)

    if (!light.biome.isNight && light.weather != BcWeather.Rain) {
        val sun = sunVectorFor(light.biome, light.moment)
        val kissColor = when (light.moment) {
            BcMoment.Morning -> Color(0x1CFFDE9E)
            BcMoment.Day -> Color(0x1CFFFCE0)
            BcMoment.Evening -> Color(0x1CDEB2FF)
        }.toArgb()
        paint.shader = RadialGradient(
            light.w * (0.5f - sun.dx * 0.34f),
            light.h * (0.5f - sun.dy * 0.34f),
            light.w * 0.56f,
            kissColor,
            0,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, light.w, light.h, paint)
    }
}

private fun softBlurBitmap(src: Bitmap): Bitmap {
    val small = Bitmap.createScaledBitmap(src, max(2, src.width / 3), max(2, src.height / 3), true)
    val blurred = Bitmap.createScaledBitmap(small, src.width, src.height, true)
    small.recycle()
    return blurred
}
