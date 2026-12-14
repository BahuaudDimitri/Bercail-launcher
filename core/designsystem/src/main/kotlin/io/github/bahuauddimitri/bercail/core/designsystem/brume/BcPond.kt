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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.bahuauddimitri.bercail.core.designsystem.R
import io.github.bahuauddimitri.bercail.core.designsystem.motion.rememberAnimationSeconds
import io.github.bahuauddimitri.bercail.core.designsystem.motion.rememberPowerSaveMode
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import kotlinx.coroutines.delay

/** Landscape and mood behind the top-down duck and frog companions. */
enum class BcPondGround {
    WaterDay,
    GrassClear,
    RainWater,
    WindGrass,
    SnowDusk,
    NightPond
}

/**
 * Calm top-down animated pond wallpaper featuring the duck and frog companions in clean vector-style landscapes with
 * weather effects and soft shadow play. Moves at 20 fps at most, freezes after 10 seconds without a touch, and stops in
 * battery saver or when Android disables animations.
 */
@Composable
fun BcPond(
    ground: BcPondGround,
    spotIndex: Int,
    active: Boolean,
    modifier: Modifier = Modifier,
    state: BcBrumeState = rememberBcBrumeState(),
    rightVeil: Boolean = true
) {
    val reduced = BcTheme.motion.reduced
    val powerSave by rememberPowerSaveMode()
    val allowed = active && !reduced && !powerSave
    LaunchedEffect(allowed, state.wakes, ground, spotIndex) {
        state.isAnimating = allowed
        if (allowed) {
            delay(POND_IDLE_FREEZE_MILLIS)
            state.isAnimating = false
        }
    }
    DisposableEffect(state) { onDispose { state.isAnimating = false } }
    SideEffect { state.compositions++ }
    SlowScreenWhileAlone(state)
    val seconds = rememberAnimationSeconds(running = state.isAnimating, start = POND_START_SECONDS)
    val sprites = rememberPondSprites()

    Canvas(modifier.clipToBounds().clearAndSetSemantics {}) {
        drawPond(seconds.value, ground, spotIndex, sprites, rightVeil)
    }
}

@Composable
private fun rememberPondSprites(): PondSprites {
    val duckIdle = ImageBitmap.imageResource(R.drawable.bc_duck_idle)
    val duckPaddle = ImageBitmap.imageResource(R.drawable.bc_duck_paddle)
    val duckAwake = ImageBitmap.imageResource(R.drawable.bc_duck_awake)
    val duckSleep = ImageBitmap.imageResource(R.drawable.bc_duck_sleep)
    val frogIdle = ImageBitmap.imageResource(R.drawable.bc_frog_idle)
    val frogBlink = ImageBitmap.imageResource(R.drawable.bc_frog_blink)
    val frogWave = ImageBitmap.imageResource(R.drawable.bc_frog_wave)
    val frogSleep = ImageBitmap.imageResource(R.drawable.bc_frog_sleep)
    val lilyPad = ImageBitmap.imageResource(R.drawable.bc_prop_lily_pad)
    val lotusPad = ImageBitmap.imageResource(R.drawable.bc_prop_lotus_pad)
    val daisies = ImageBitmap.imageResource(R.drawable.bc_prop_daisies)
    val snowStone = ImageBitmap.imageResource(R.drawable.bc_prop_snow_stone)
    return remember(duckIdle, frogIdle, lilyPad) {
        PondSprites(
            duckIdle = duckIdle,
            duckPaddle = duckPaddle,
            duckAwake = duckAwake,
            duckSleep = duckSleep,
            frogIdle = frogIdle,
            frogBlink = frogBlink,
            frogWave = frogWave,
            frogSleep = frogSleep,
            lilyPad = lilyPad,
            lotusPad = lotusPad,
            daisies = daisies,
            snowStone = snowStone
        )
    }
}

internal const val POND_START_SECONDS = 12f
private const val POND_IDLE_FREEZE_MILLIS = 10_000L
