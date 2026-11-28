package io.github.bahuauddimitri.bercail.core.designsystem.motion

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.OnBackInvokedOverlayInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import kotlin.coroutines.cancellation.CancellationException

/**
 * Where the system back gesture is, as what closes shows it: its progress eased as Material does
 * (0.1, 0.1, 0, 1), so that the start of the gesture shows at once and the end of it less and less.
 */
internal fun backEased(progress: Float): Float = BACK_EASING.transform(progress.coerceIn(0f, 1f))

/** Which way what closes slides while the back gesture runs: away from the edge it comes from, 0 from neither. */
internal fun awayFrom(edge: Int): Float = when (edge) {
    BackEventCompat.EDGE_LEFT -> 1f
    BackEventCompat.EDGE_RIGHT -> -1f
    else -> 0f
}

/**
 * The system back gesture while [enabled], followed as it runs: [onProgress] gets how far it has gone, eased
 * ([backEased]), and the edge it comes from; let go, [onBack] is called; taken back, [onCancel]. Without animations,
 * nothing follows the gesture: back acts once it is let go, as before.
 * Battery rule: nothing runs outside the gesture; Android calls in only while the finger is on it.
 */
@Composable
internal fun BackGesture(
    enabled: Boolean,
    onProgress: (progress: Float, edge: Int) -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit
) {
    val follows = !BcTheme.motion.reduced
    val progress by rememberUpdatedState(onProgress)
    val cancel by rememberUpdatedState(onCancel)
    val back by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { event -> if (follows) progress(backEased(event.progress), event.swipeEdge) }
        } catch (taken: CancellationException) {
            cancel()
            throw taken
        }
        back()
    }
}

/**
 * The system back gesture goes back along [transition], from its second screen to its first: while it runs, the
 * transition goes part of the way, up to 35 % of it at the end of the gesture, at most 20 times per second like the
 * rest of it; let go, it plays the rest of the way on its spring and [onBack] is called; taken back, it settles back
 * on the second screen. Without animations, it only plays once let go.
 */
@Composable
fun BackGestureAlong(transition: BcHeldTransition, onBack: () -> Unit) {
    BackGesture(
        enabled = true,
        onProgress = { progress, _ -> transition.holdAt(1f - BACK_REACH * progress) },
        onCancel = { transition.playTo(1f) },
        onBack = {
            transition.playTo(0f)
            onBack()
        }
    )
}

/**
 * [content] shown in a window of its own (a popup, focused) takes the back gesture there and hands it, as it runs,
 * to the handlers of the [screen] it opened from ([BackGesture] inside it included); on its own, the window would only
 * close at the end of the gesture, without showing anything. [screen] is read outside the window.
 */
@Composable
internal fun BackInOwnWindow(screen: NavigationEventDispatcherOwner?, content: @Composable () -> Unit) {
    val window = LocalView.current
    DisposableEffect(screen, window) {
        val dispatcher = screen?.navigationEventDispatcher
        val gesture = window.findOnBackInvokedDispatcher()?.let(::OnBackInvokedOverlayInput)
        if (dispatcher != null && gesture != null) dispatcher.addInput(gesture)
        onDispose { if (dispatcher != null && gesture != null) dispatcher.removeInput(gesture) }
    }
    if (screen == null) {
        content()
    } else {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides screen, content = content)
    }
}

/** Material's easing of the back gesture's progress. */
private val BACK_EASING = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/** How much of the way back the gesture shows, at its end. */
private const val BACK_REACH = 0.35f
