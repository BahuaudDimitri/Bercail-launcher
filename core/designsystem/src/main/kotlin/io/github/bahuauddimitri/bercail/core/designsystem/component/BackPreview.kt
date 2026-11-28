package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.animation.core.animate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import io.github.bahuauddimitri.bercail.core.designsystem.motion.BackGesture
import io.github.bahuauddimitri.bercail.core.designsystem.motion.awayFrom
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMotion
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcSpring
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * What the system back gesture shows of what it will close: [progress] goes from 0, at rest, to 1, the gesture at its
 * end (eased as Material does), and [away] says which way it slides, away from the edge the gesture comes from.
 * Taken back, it goes back to 0 on [spring]. Nothing runs outside the gesture and that settle.
 */
@Stable
internal class BackPreview(private val scope: CoroutineScope) {
    private val shown = mutableFloatStateOf(0f)
    private val side = mutableFloatStateOf(0f)
    private var settling: Job? = null
    var spring: BcSpring = BcMotion.forAnimatorScale(1f).sheet

    /** From 0, at rest, to 1, the back gesture at its end. */
    val progress: Float get() = shown.floatValue

    /** 1 to slide right (the gesture comes from the left edge), -1 to slide left, 0 not at all. */
    val away: Float get() = side.floatValue

    fun follow(progress: Float, edge: Int) {
        settling?.cancel()
        shown.floatValue = progress
        side.floatValue = awayFrom(edge)
    }

    /** Back to rest, on [spring], from where it is. */
    fun settle() {
        settling?.cancel()
        val from = shown.floatValue
        if (from == 0f) return
        settling = scope.launch {
            animate(from, 0f, animationSpec = spring.spec(SETTLED)) { value, _ -> shown.floatValue = value }
        }
    }
}

/**
 * The system back gesture, while [enabled], previewed by what it closes: let go, [onBack] is called, and the preview
 * either stays where it was, for a sheet that goes away with it ([keepsAfterBack]), or settles back on the [spring]
 * of what it moves; taken back, it settles back on that spring.
 */
@Composable
internal fun rememberBackPreview(
    enabled: Boolean,
    spring: (BcMotion) -> BcSpring,
    keepsAfterBack: Boolean = false,
    onBack: () -> Unit
): BackPreview {
    val scope = rememberCoroutineScope()
    val preview = remember(scope) { BackPreview(scope) }
    val chosen = spring(BcTheme.motion)
    SideEffect { preview.spring = chosen }
    BackGesture(enabled, onProgress = preview::follow, onCancel = preview::settle) {
        onBack()
        if (!keepsAfterBack) preview.settle()
    }
    return preview
}

/**
 * A sheet during the back gesture, as Material 3's sheets: it shrinks from its bottom edge, up to 48 dp narrower in
 * all and its top 24 dp lower. Its glass shrinks with it ([keepsShapeInSheet] keeps its content's proportions).
 */
internal fun Modifier.shrinksLikeSheet(back: BackPreview): Modifier = graphicsLayer {
    val progress = back.progress
    if (progress > 0f && size.width > 0f && size.height > 0f) {
        scaleX = sheetScaleX(progress)
        scaleY = sheetScaleY(progress)
        transformOrigin = TransformOrigin(CENTRE, BOTTOM)
    }
}

/** The content of a sheet shrunk by [shrinksLikeSheet], kept in its proportions, from its top. */
internal fun Modifier.keepsShapeInSheet(back: BackPreview): Modifier = graphicsLayer {
    val progress = back.progress
    if (progress > 0f && size.width > 0f && size.height > 0f) {
        scaleY = sheetScaleX(progress) / sheetScaleY(progress)
        transformOrigin = TransformOrigin(CENTRE, TOP)
    }
}

private fun GraphicsLayerScope.sheetScaleX(progress: Float): Float =
    1f - min(SHEET_NARROWER.toPx(), size.width) * progress / size.width

private fun GraphicsLayerScope.sheetScaleY(progress: Float): Float =
    1f - min(SHEET_LOWER.toPx(), size.height) * progress / size.height

/**
 * A full screen during the back gesture (the search, the settings), as Material's full screens: it shrinks to 90 %,
 * its corners round up to 32 dp, and it slides 8 dp away from the edge the gesture comes from.
 */
internal fun Modifier.shrinksLikeScreen(back: BackPreview): Modifier = graphicsLayer {
    val progress = back.progress
    if (progress > 0f) {
        val scale = 1f - SCREEN_SMALLER * progress
        scaleX = scale
        scaleY = scale
        translationX = back.away * SCREEN_SHIFT.toPx() * progress
        // The corners are drawn before the layer shrinks: as large again, they come out at their size.
        shape = RoundedCornerShape(SCREEN_CORNER * progress / scale)
        clip = true
    }
}

/** A small menu during the back gesture: it fades, and shrinks a little towards its bottom, where its icon is. */
internal fun Modifier.fadesLikeMenu(back: BackPreview): Modifier = graphicsLayer {
    val progress = back.progress
    if (progress > 0f) {
        alpha = 1f - MENU_FADE * progress
        scaleX = 1f - MENU_SMALLER * progress
        scaleY = 1f - MENU_SMALLER * progress
        transformOrigin = TransformOrigin(CENTRE, BOTTOM)
    }
}

private const val CENTRE = 0.5f
private const val TOP = 0f
private const val BOTTOM = 1f
private const val SETTLED = 0.001f
private val SHEET_NARROWER = 48.dp
private val SHEET_LOWER = 24.dp
private const val SCREEN_SMALLER = 0.1f
private val SCREEN_SHIFT = 8.dp
private val SCREEN_CORNER = 32.dp
private const val MENU_SMALLER = 0.05f
private const val MENU_FADE = 0.6f
