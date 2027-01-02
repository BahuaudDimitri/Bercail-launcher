package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.bahuauddimitri.bercail.core.designsystem.motion.rememberAnimationSeconds
import io.github.bahuauddimitri.bercail.core.designsystem.motion.rememberPowerSaveMode
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import kotlinx.coroutines.delay

/** Twelve seasonal and time-of-day flat-geometric biomes behind the duck and frog companions. */
enum class BcPondGround {
    SpringPond,
    SpringGlade,
    SakuraPond,
    DawnPond,
    SummerPond,
    SummerGlade,
    AutumnSunset,
    AutumnGlade,
    TwilightPond,
    WinterSnow,
    NightPond,
    NightGlade
}

private class PondTapState(
    var duckAt: Float = NO_TAP,
    var frogAt: Float = NO_TAP,
    var waterAt: Float = NO_TAP,
    var waterX: Float = 0.5f,
    var waterY: Float = 0.5f,
    var origin: Offset = Offset.Zero
)

/**
 * Calm top-down 5-plane flat-geometric modular pond wallpaper featuring the animated duck and frog companions,
 * anchored mossy banks, faceted boulders, botanical leaf-fan canopies, sinuous fish, and live weather. Moves at
 * 20 fps at most, freezes after 10 seconds without a touch, and stops in battery saver or when Android disables
 * animations.
 */
@Composable
fun BcPond(
    ground: BcPondGround,
    spotIndex: Int,
    active: Boolean,
    modifier: Modifier = Modifier,
    state: BcBrumeState = rememberBcBrumeState(),
    rightVeil: Boolean = true,
    weather: BcWeather = BcWeather.Clear,
    daySeed: Int = 1
) {
    val reduced = BcTheme.motion.reduced
    val moment = BcTheme.moment
    val powerSave by rememberPowerSaveMode()
    val allowed = active && !reduced && !powerSave
    val seconds = rememberAnimationSeconds(running = state.isAnimating, start = POND_START_SECONDS)
    val taps = remember { PondTapState() }
    LaunchedEffect(allowed, state.wakes, ground, spotIndex) {
        if (allowed && state.wakes > 0) {
            if (state.lastTouchX in 0f..1f && state.lastTouchY in 0f..1f) {
                taps.waterAt = seconds.value
                taps.waterX = state.lastTouchX
                taps.waterY = state.lastTouchY
            }
            when (pondHitAt(state.lastTouchX, state.lastTouchY, spotIndex)) {
                PondHit.Duck -> taps.duckAt = seconds.value
                PondHit.Frog -> taps.frogAt = seconds.value
                PondHit.None -> Unit
            }
        }
        state.isAnimating = allowed
        if (allowed) {
            delay(POND_IDLE_FREEZE_MILLIS)
            state.isAnimating = false
        }
    }
    DisposableEffect(state) { onDispose { state.isAnimating = false } }
    SideEffect { state.compositions++ }
    SlowScreenWhileAlone(state)

    val composition = remember(daySeed, ground, spotIndex) { composePondDay(daySeed, ground, spotIndex) }

    Canvas(
        modifier
            .clipToBounds()
            .onGloballyPositioned { taps.origin = it.positionInRoot() }
            .clearAndSetSemantics {}
    ) {
        val frame = PondFrame(
            seconds = seconds.value,
            ground = ground,
            weather = weather,
            spotIndex = spotIndex,
            moment = moment,
            duckTapAt = taps.duckAt,
            frogTapAt = taps.frogAt,
            waterTapAt = taps.waterAt,
            waterTapX = taps.waterX,
            waterTapY = taps.waterY
        )
        val shelf = state.snowShelf.let { if (it == Rect.Zero) it else it.translate(-taps.origin.x, -taps.origin.y) }
        drawPond(frame, composition, rightVeil, shelf)
    }
}

/** Reports this element's root bounds as a snow- and rain-catching ledge for [BcPond] while [active]. */
fun Modifier.snowShelfFor(state: BcBrumeState, active: Boolean = true): Modifier = onGloballyPositioned { coords ->
    state.snowShelf = if (active && coords.isAttached) coords.boundsInRoot() else Rect.Zero
}

/** Clears any reported weather ledge on [BcBrumeState]. */
fun BcBrumeState.clearSnowShelf() {
    snowShelf = Rect.Zero
}

internal const val POND_START_SECONDS = 12f
private const val POND_IDLE_FREEZE_MILLIS = 10_000L
