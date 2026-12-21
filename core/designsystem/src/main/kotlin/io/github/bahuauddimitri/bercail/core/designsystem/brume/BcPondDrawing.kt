@file:Suppress("MagicNumber") // 5-plane studio renderer and unified shadow alignment constants.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class PondFrame(
    val seconds: Float,
    val ground: BcPondGround,
    val weather: BcWeather,
    val spotIndex: Int,
    val moment: BcMoment,
    val duckTapAt: Float = NO_TAP,
    val frogTapAt: Float = NO_TAP
) {
    fun dayWash(): Color {
        val soft = weather == BcWeather.Rain || weather == BcWeather.Snow
        return when (moment) {
            BcMoment.Morning -> Color(0xFFFFCE8A).copy(alpha = if (soft) 0.12f else 0.28f)
            BcMoment.Evening -> Color(0xFFCDA0FF).copy(alpha = if (soft) 0.14f else 0.28f)
            BcMoment.Day -> Color(0x14F4FFF0)
        }
    }
}

internal data class PondDrawBundle(
    val composition: PondComposition,
    val assets: PondBiomeAssets,
    val rightVeil: Boolean = true,
    val snowShelf: Rect = Rect.Zero
)

internal data class PondSprites(
    val duckIdle: ImageBitmap,
    val duckPaddle: ImageBitmap,
    val duckAwake: ImageBitmap,
    val duckSleep: ImageBitmap,
    val frogIdle: ImageBitmap,
    val frogBlink: ImageBitmap,
    val frogWave: ImageBitmap,
    val frogSleep: ImageBitmap
)

private data class PropDrawPass(
    val depthTone: DepthTone,
    val biome: PondBiomeSpec,
    val sun: SunVector,
    val shadowPx: Float,
    val shadowAlpha: Float,
    val reflectionShiftY: Float = 0f
)

private data class SpriteDraw(
    val bitmap: ImageBitmap,
    val center: Offset,
    val sizePx: Float,
    val motion: SpriteMotion,
    val biome: PondBiomeSpec,
    val sun: SunVector
)

private data class ShadowPass(
    val depthTone: DepthTone,
    val shadowColor: Color,
    val sun: SunVector,
    val offsetPx: Float,
    val alpha: Float
)

internal fun DrawScope.drawPond(frame: PondFrame, bundle: PondDrawBundle) {
    val biome = biomeSpecFor(frame.ground)
    val sun = sunVectorFor(biome, frame.moment)
    val comp = bundle.composition
    val assets = bundle.assets
    val t = frame.seconds
    val unit = size.width / 340f
    val windAmp = if (frame.weather == BcWeather.Wind) 0.032f else 0.009f
    val midPass = PropDrawPass(DepthTone.Mid, biome, sun, if (biome.isWater) 5f else 3f, 0.17f, 5f)
    val shorePass = PropDrawPass(DepthTone.Shore, biome, sun, 7f, 0.22f, 7f)

    drawPondGround(frame, biome, assets.ground)
    drawPropLayer(comp.submerged, assets, DepthTone.Mid)
    drawGroundedProps(comp.mid, assets, midPass) { item ->
        if (biome.isWater && item.key != PondPropKey.MidBlossomA && item.key != PondPropKey.MidBlossomB) {
            val r = size.width * item.scale * 0.24f + sin(t * 0.9f + item.phase) * 1.4f * unit
            val pt = Offset(item.cx * size.width, item.cy * size.height)
            drawBrokenRing(pt, r, item.rotDeg, BrokenRingStyle(1f * unit, Color(0x38DAFAF2), 0.92f))
        }
    }
    drawSmallProps(comp.smallProps, assets, biome, sun, t)
    drawMicroDetails(t, comp.microDetails, biome, frame.weather)
    drawGroundedProps(comp.shore, assets, shorePass) { item ->
        if (biome.isWater && (item.key == PondPropKey.FgBouldersA || item.key == PondPropKey.FgBouldersB)) {
            val r = size.width * item.scale * 0.28f + sin(t * 0.78f + item.phase) * 1.2f * unit
            val pt = Offset(item.cx * size.width, item.cy * size.height)
            drawBrokenRing(pt, r, item.rotDeg, BrokenRingStyle(0.95f * unit, Color(0x33DAFAF2), 0.88f))
        }
    }
    val fast = if (frame.weather == BcWeather.Wind) 1.85f else 0.72f
    val nearFast = if (frame.weather == BcWeather.Wind) 2.0f else 0.80f
    drawPropShadows(comp.canopyMid, assets, ShadowPass(DepthTone.Canopy, biome.shadow, sun, 14f, 0.20f)) { idx ->
        sin(t * fast + idx * 1.7f) * windAmp
    }
    drawPropShadows(comp.canopyNear, assets, ShadowPass(DepthTone.Near, biome.shadow, sun, 20f, 0.14f)) { idx ->
        sin(t * nearFast + idx * 2.1f + 0.8f) * windAmp * 1.35f
    }
    drawActors(frame, biome, sun, assets.sprites)
    drawPropLayer(comp.canopyMid, assets, DepthTone.Canopy) { idx -> sin(t * fast + idx * 1.7f) * windAmp }
    drawPropLayer(comp.canopyNear, assets, DepthTone.Near) { idx ->
        sin(t * nearFast + idx * 2.1f + 0.8f) * windAmp * 1.35f
    }
    drawPondAtmosphereGlue(frame, biome, comp, assets.grain)
    drawPondWeather(t, biome, frame.weather, bundle.snowShelf)
    drawPondVeils(bundle.rightVeil, extraContrast = biome.isSnow)
}

private val GLOW_SEASONS = setOf(BiomeSeason.Dawn, BiomeSeason.Sunset, BiomeSeason.Twilight)

private fun DrawScope.drawPondGround(frame: PondFrame, biome: PondBiomeSpec, groundBitmap: ImageBitmap) {
    val w = size.width
    val h = size.height
    drawImage(
        image = groundBitmap,
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
    if (!biome.isNight) drawRect(frame.dayWash(), blendMode = BlendMode.Softlight)
    if (frame.weather == BcWeather.Rain && !biome.isNight) drawRect(Color(0x331C2E3A))
    if (biome.season in GLOW_SEASONS || (biome.isNight && !biome.isWater)) {
        val g = biome.glow
        drawGlowCircle(g.color, g.alpha * 0.45f, Offset(w * g.cx, h * g.cy), max(w, h) * g.radiusFactor)
    }
    drawGroundLifeOverlays(frame.seconds, biome, frame.weather)
    val vigBrush = Brush.radialGradient(
        0.34f to Color.Transparent,
        1f to biome.shadow.copy(alpha = 0.22f),
        center = Offset(w * 0.5f, h * 0.48f),
        radius = max(w, h) * 0.66f
    )
    drawRect(vigBrush)
}

private fun DrawScope.drawGroundedProps(
    items: List<PondPlacedProp>,
    assets: PondBiomeAssets,
    pass: PropDrawPass,
    beforeEach: (PondPlacedProp) -> Unit = {}
) {
    if (items.isEmpty()) return
    if (pass.biome.isWater && pass.reflectionShiftY > 0f) {
        val refPass = ShadowPass(pass.depthTone, pass.biome.shadow, SunVector(0f, 1f), pass.reflectionShiftY, 0.11f)
        drawPropShadows(items, assets, refPass)
    }
    val contactDist = if (pass.depthTone == DepthTone.Mid) 1.5f else 2f
    drawPropShadows(items, assets, ShadowPass(pass.depthTone, pass.biome.shadow, pass.sun, contactDist, 0.15f))
    val mainPass = ShadowPass(pass.depthTone, pass.biome.shadow, pass.sun, pass.shadowPx, pass.shadowAlpha)
    drawPropShadows(items, assets, mainPass)
    val unitScale = size.width / 340f
    items.forEach { item ->
        beforeEach(item)
        val bmp = assets.props[item.key to pass.depthTone] ?: return@forEach
        drawPlacedBitmap(bmp, item, unitScale, 0f)
    }
}

private fun DrawScope.drawSmallProps(
    items: List<PondPlacedProp>,
    assets: PondBiomeAssets,
    biome: PondBiomeSpec,
    sun: SunVector,
    t: Float
) {
    if (items.isEmpty()) return
    if (biome.isWater) {
        drawPropShadows(items, assets, ShadowPass(DepthTone.Mid, biome.shadow, SunVector(0f, 1f), 3f, 0.10f))
    }
    drawPropShadows(items, assets, ShadowPass(DepthTone.Mid, biome.shadow, sun, 1.5f, 0.14f))
    val unitScale = size.width / 340f
    items.forEach { item ->
        val sway = if (biome.isWater) sin(t * 0.7f + item.phase) * 1.8f else 0f
        val bmp = assets.props[item.key to DepthTone.Mid] ?: return@forEach
        drawPlacedBitmap(bmp, item, unitScale, sway)
    }
}

private fun DrawScope.drawPropLayer(
    items: List<PondPlacedProp>,
    assets: PondBiomeAssets,
    depthTone: DepthTone,
    swayRad: (Int) -> Float = { 0f }
) {
    val unitScale = size.width / 340f
    items.forEachIndexed { idx, item ->
        val bmp = assets.props[item.key to depthTone] ?: return@forEachIndexed
        drawPlacedBitmap(bmp, item, unitScale, swayRad(idx) * (180f / PI.toFloat()))
    }
}

private fun DrawScope.drawPropShadows(
    items: List<PondPlacedProp>,
    assets: PondBiomeAssets,
    pass: ShadowPass,
    swayRad: (Int) -> Float = { 0f }
) {
    val unitScale = size.width / 340f
    val filter = ColorFilter.tint(pass.shadowColor, BlendMode.SrcIn)
    val offX = pass.sun.dx * pass.offsetPx * unitScale
    val offY = pass.sun.dy * pass.offsetPx * unitScale
    items.forEachIndexed { idx, item ->
        val bmp = assets.props[item.key to pass.depthTone] ?: return@forEachIndexed
        val propScale = item.scale * item.key.sizeBoost * unitScale
        val sw = (bmp.width * propScale).roundToInt().coerceAtLeast(1)
        val sh = (bmp.height * propScale).roundToInt().coerceAtLeast(1)
        withTransform({
            translate(item.cx * size.width + offX, item.cy * size.height + offY)
            rotate(item.rotDeg + swayRad(idx) * (180f / PI.toFloat()), Offset.Zero)
            scale(if (item.flipX) -1f else 1f, 1f, Offset.Zero)
        }) {
            drawImage(
                image = bmp,
                dstOffset = IntOffset(-sw / 2, -sh / 2),
                dstSize = IntSize(sw, sh),
                alpha = pass.alpha,
                colorFilter = filter
            )
        }
    }
}

private fun DrawScope.drawPlacedBitmap(bmp: ImageBitmap, item: PondPlacedProp, unitScale: Float, extraDeg: Float) {
    val propScale = item.scale * item.key.sizeBoost * unitScale
    val sw = (bmp.width * propScale).roundToInt().coerceAtLeast(1)
    val sh = (bmp.height * propScale).roundToInt().coerceAtLeast(1)
    withTransform({
        translate(item.cx * size.width, item.cy * size.height)
        rotate(item.rotDeg + extraDeg, Offset.Zero)
        scale(if (item.flipX) -1f else 1f, 1f, Offset.Zero)
    }) {
        drawImage(
            image = bmp,
            dstOffset = IntOffset(-sw / 2, -sh / 2),
            dstSize = IntSize(sw, sh),
            alpha = item.alpha,
            filterQuality = FilterQuality.High
        )
    }
}

private fun DrawScope.drawActors(frame: PondFrame, biome: PondBiomeSpec, sun: SunVector, sprites: PondSprites) {
    val spot = spotLayoutAt(frame.spotIndex)
    val t = frame.seconds
    val w = size.width
    val duckYOff = if (biome.isWater) sin(t * 1.1f) * 2.5f * (w / 340f) else 0f
    val frogYOff = if (biome.isWater) cos(t * 0.95f + 1.1f) * 2.0f * (w / 340f) else 0f
    val duckCenter = Offset(spot.duck.x * w, spot.duck.y * size.height + duckYOff)
    val frogCenter = Offset(spot.frog.x * w, spot.frog.y * size.height + frogYOff)
    val duck = duckPoseAt(frame, spot.duck.deg, biome.sleep, sprites)
    val frog = frogPoseAt(frame, spot.frog.deg, biome.sleep, sprites, w)
    val duckSize = w * 0.30f
    val frogSize = w * 0.175f

    if (biome.isWater) {
        val targets = listOf(
            RippleTarget(duckCenter, duckSize * 0.44f, duck.motion.deg, 0.15f),
            RippleTarget(frogCenter, frogSize * 0.46f, frog.motion.deg, 0.65f)
        )
        drawFloatingWaterRipples(t, biome, frame.weather, targets, duck.splashProgress)
    } else if (biome.isSnow || frame.weather == BcWeather.Snow) {
        drawSnowFootprints(duckCenter, duck.motion.deg, frogCenter, frog.motion.deg)
    }
    drawCompanion(SpriteDraw(frog.bitmap, frogCenter, frogSize, frog.motion, biome, sun), frame.weather)
    drawCompanion(SpriteDraw(duck.bitmap, duckCenter, duckSize, duck.motion, biome, sun), frame.weather)
}

private fun DrawScope.drawCompanion(spec: SpriteDraw, weather: BcWeather) {
    val box = spec.sizePx.roundToInt().coerceAtLeast(1)
    val half = box / 2
    val dst = IntOffset(-half, -half)
    val sz = IntSize(box, box)
    val liftNorm = (spec.motion.liftPx / spec.sizePx.coerceAtLeast(1f)).coerceIn(0f, 0.25f)
    val hPx = (if (spec.biome.isWater) 13f else 5f) * (size.width / 340f)
    val shOff = Offset(
        spec.center.x + spec.sun.dx * hPx + spec.motion.liftPx * 0.32f,
        spec.center.y + spec.sun.dy * hPx + spec.motion.liftPx * 0.50f
    )
    if (spec.biome.isWater) {
        withTransform({
            translate(spec.center.x, spec.center.y + spec.sizePx * 0.14f - spec.motion.liftPx * 0.3f)
            scale(spec.motion.scaleX, spec.motion.scaleY * 0.70f, Offset.Zero)
            rotate(spec.motion.deg, Offset.Zero)
        }) {
            drawImage(spec.bitmap, dstOffset = dst, dstSize = sz, alpha = 0.16f)
        }
    }
    val occAlpha = if (spec.biome.isWater) 0.26f else 0.34f
    val occColors = listOf(spec.biome.shadow.copy(alpha = occAlpha), Color.Transparent)
    val occBrush = Brush.radialGradient(occColors, Offset.Zero, spec.sizePx * 0.42f)
    withTransform({
        translate(spec.center.x, spec.center.y + spec.sizePx * 0.17f)
        scale(1.04f, if (spec.biome.isWater) 0.56f else 0.50f, Offset.Zero)
    }) {
        drawCircle(occBrush, radius = spec.sizePx * 0.42f * (1f - liftNorm * 0.6f), center = Offset.Zero)
    }
    val fade = (1f - liftNorm * 2.2f).coerceIn(0.45f, 1f)
    val shadowFilter = ColorFilter.tint(spec.biome.shadow, BlendMode.SrcIn)
    listOf(0.95f to 0.14f, 1.06f to 0.08f).forEach { (spread, alpha) ->
        withTransform({
            translate(shOff.x, shOff.y)
            rotate(spec.motion.deg, Offset.Zero)
            scale(spec.motion.scaleX * spread, spec.motion.scaleY * spread, Offset.Zero)
        }) {
            drawImage(spec.bitmap, dstOffset = dst, dstSize = sz, alpha = alpha * fade, colorFilter = shadowFilter)
        }
    }
    if (spec.biome.isNight) {
        val rimPos = spec.center + Offset(spec.sizePx * 0.14f, -spec.sizePx * 0.14f)
        drawGlowCircle(Color(0xFF8ED4F8), 0.18f, rimPos, spec.sizePx * 0.48f)
    } else if (weather != BcWeather.Rain) {
        val rimPos = spec.center - Offset(spec.sun.dx * spec.sizePx * 0.14f, spec.sun.dy * spec.sizePx * 0.14f)
        drawGlowCircle(Color(0xFFFFFCE0), 0.10f, rimPos, spec.sizePx * 0.50f)
    }
    withTransform({
        translate(spec.center.x, spec.center.y - spec.motion.liftPx)
        rotate(spec.motion.deg, Offset.Zero)
        scale(spec.motion.scaleX, spec.motion.scaleY, Offset.Zero)
    }) {
        drawImage(spec.bitmap, dstOffset = dst, dstSize = sz, filterQuality = FilterQuality.High)
    }
}

private fun DrawScope.drawPondVeils(rightVeil: Boolean, extraContrast: Boolean) {
    val topH = 200.dp.toPx().coerceAtMost(size.height)
    val topAlpha = if (extraContrast) 0.72f else 0.58f
    drawRect(
        brush = Brush.verticalGradient(
            0f to BcColors.nightTop.copy(alpha = topAlpha),
            0.68f to BcColors.nightTop.copy(alpha = if (extraContrast) 0.34f else 0.24f),
            1f to Color.Transparent,
            endY = topH
        ),
        size = size.copy(height = topH)
    )
    if (extraContrast) {
        val footH = 190.dp.toPx().coerceAtMost(size.height)
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                1f to BcColors.nightTop.copy(alpha = 0.52f),
                startY = size.height - footH,
                endY = size.height
            ),
            topLeft = Offset(0f, size.height - footH),
            size = size.copy(height = footH)
        )
    }
    if (!rightVeil) return
    val rightW = 150.dp.toPx().coerceAtMost(size.width)
    val startX = size.width - rightW
    drawRect(
        brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.40f to BcColors.nightTop.copy(alpha = 0.14f),
            0.75f to BcColors.nightTop.copy(alpha = 0.30f),
            1f to BcColors.nightTop.copy(alpha = 0.42f),
            startX = startX,
            endX = size.width
        ),
        topLeft = Offset(startX, 0f),
        size = size.copy(width = rightW)
    )
}
