package io.github.bahuauddimitri.bercail.core.designsystem.component

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * What the sheets frost: the background drawn under [frostSource] (Brume). It is recorded only while a sheet asks
 * for it, and only when the background draws anyway: a still Brume is recorded once, then costs nothing more.
 */
@Stable
class BcFrost internal constructor(internal val picture: GraphicsLayer) {
    /** Where the background lies on the screen. */
    internal var origin by mutableStateOf(Offset.Zero)

    /** How many open sheets want the frost: the background is recorded while one does. */
    internal var wanting by mutableIntStateOf(0)

    /** How many times the background was recorded for the glass. */
    internal var recordings = 0

    /** How many times the blurred copy for the sheet was recorded. */
    internal var blurRecordings = 0
}

/** Cached blur parameters and source version for one sheet so unchanged drags/redraws avoid re-blurring. */
internal class FrostCache {
    var density = Float.NaN
    var effect: ComposeRenderEffect? = null
    var recordings = -1
    var size = IntSize.Zero
}

/** The frost of a screen: one per screen, shared by the background and its sheets. */
@Composable
fun rememberBcFrost(): BcFrost {
    val picture = rememberGraphicsLayer()
    return remember(picture) { BcFrost(picture) }
}

/** Marks the background that the sheets of [frost] blur behind them. */
fun Modifier.frostSource(frost: BcFrost): Modifier = this
    .onGloballyPositioned { frost.origin = it.positionInRoot() }
    .drawWithContent {
        if (frost.wanting > 0) {
            frost.picture.record { this@drawWithContent.drawContent() }
            frost.recordings++
            drawLayer(frost.picture)
        } else {
            drawContent()
        }
    }

/** How the glass of a sheet is drawn, for the tests: frosted over a still Brume, tinted otherwise. */
internal enum class SheetGlass { Frosted, Tinted }

internal val SheetGlassKey = SemanticsPropertyKey<SheetGlass>("SheetGlass")

/**
 * Draws behind a sheet the background of [frost], blurred by 36 dp and saturated by 1.7, at the place it has on
 * the screen. [blurred] holds the blurred copy; [cache] avoids rebuilding the effect and re-recording unchanged
 * frames; [shown] is how much of it shows; [origin] is where the sheet lies on the screen.
 */
internal fun Modifier.frostedBehind(
    frost: BcFrost,
    blurred: GraphicsLayer,
    cache: FrostCache,
    shown: () -> Float,
    origin: () -> Offset
): Modifier = drawBehind {
    if (density != cache.density) {
        cache.effect = frostEffect(this)
        cache.density = density
        blurred.renderEffect = cache.effect
    }
    val pictureSize = frost.picture.size
    val validSize = pictureSize.width > 0 && pictureSize.height > 0
    if (validSize && (frost.recordings != cache.recordings || pictureSize != cache.size)) {
        blurred.record(pictureSize) { drawLayer(frost.picture) }
        cache.recordings = frost.recordings
        cache.size = pictureSize
        frost.blurRecordings++
    }
    blurred.alpha = shown()
    val shift = frost.origin - origin()
    translate(shift.x, shift.y) { drawLayer(blurred) }
}

private fun frostEffect(density: Density) = with(density) {
    val radius = FROST_BLUR.toPx()
    val saturation = ColorMatrix().apply { setSaturation(FROST_SATURATION) }
    RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(saturation),
        RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
    ).asComposeRenderEffect()
}

private val FROST_BLUR = 36.dp
private const val FROST_SATURATION = 1.7f
