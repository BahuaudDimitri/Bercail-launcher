@file:Suppress("MagicNumber") // Tuned spontaneous micro-scenes and automatic rotation timings from the face bench.

package io.github.bahuauddimitri.bercail.core.designsystem.component

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Running micro-scene and its elapsed seconds. */
internal data class ActiveScene(val scene: FaceScene, var time: Float, val duration: Float)

/** Position and opacity of the curious firefly dot in face units. */
internal data class FireflyPos(val x: Float, val y: Float, val alpha: Float)

/** Expanding exhale ring behind the eyes during a yawn. */
internal data class BreathRing(val radius: Float, val alpha: Float)

private const val WAIT_ESCALATE_SECONDS = 120f
private const val WAIT_ROTATE_SECONDS = 20f
private const val SLEEPY_ROTATE_SECONDS = 14f
private const val EUREKA_CYCLE = 5.2f

internal fun sceneDuration(scene: FaceScene): Float = when (scene) {
    FaceScene.Yawn -> 2.0f

    FaceScene.WakeUp -> 1.5f

    FaceScene.Impatient -> 1.7f

    FaceScene.Firefly -> 2.4f

    FaceScene.Wink -> 0.78f
}

/** Overrides the target pose while a micro-scene is playing. */
internal fun FloatArray.applyScenePose(active: ActiveScene, firefly: FireflyPos?) {
    when (active.scene) {
        FaceScene.Yawn -> applyYawnScene(active.time)

        FaceScene.WakeUp -> applyWakeUpScene(active.time)

        FaceScene.Impatient -> {
            val p0 = active.time / active.duration
            this[P.TILT] = 0.155f * sin(p0 * PI.toFloat())
            this[P.ASYM_SIZE] = 0.20f
            this[P.X] = sin(p0 * PI.toFloat() * 3f) * 0.14f
            if (active.time > 0.55f && active.time < 1.2f) {
                this[P.LIFT] = -abs(sin((active.time - 0.55f) / 0.65f * PI.toFloat() * 2f)) * 0.065f
            }
        }

        FaceScene.Firefly -> firefly?.let {
            this[P.X] = (it.x * 0.48f).coerceIn(-0.26f, 0.26f)
            this[P.Y] = (it.y * 0.42f).coerceIn(-0.14f, 0.05f)
            this[P.HEIGHT] = 0.52f * (1f + 0.10f * it.alpha)
            this[P.WIDTH] = 0.37f * (1f + 0.06f * it.alpha)
            this[P.LID] = 0f
            this[P.TILT] = (it.x * 0.16f).coerceIn(-0.12f, 0.12f)
        }

        FaceScene.Wink -> {
            this[P.ASYM_CHEEK] = 0.85f
            this[P.CHEEK] = 0.28f
            this[P.ASYM_SIZE] = -0.10f
            this[P.TILT] = -0.075f
            this[P.BLUSH] = 0.32f
        }
    }
}

private fun FloatArray.applyYawnScene(t: Float) {
    when {
        t < 0.32f -> {
            val a = faceEase(t / 0.32f)
            this[P.HEIGHT] = 0.54f + 0.08f * a
            this[P.WIDTH] = 0.36f - 0.02f * a
            this[P.LID] = 0.04f
            this[P.LIFT] = -0.03f * a
        }

        t < 1.25f -> {
            val hold = sin(((t - 0.32f) / 0.93f).coerceIn(0f, 1f) * PI.toFloat())
            this[P.HEIGHT] = 0.30f
            this[P.WIDTH] = 0.46f
            this[P.CHEEK] = 0.78f * hold
            this[P.LID] = 0.14f
            this[P.LIFT] = -0.045f * hold
            this[P.TILT] = -0.095f * hold
            this[P.BLUSH] = 0.35f * hold
        }

        else -> {
            val s = ((t - 1.25f) / 0.75f).coerceIn(0f, 1f)
            this[P.LID] = 0.44f
            this[P.HEIGHT] = 0.32f
            this[P.LIFT] = 0.035f * sin(s * PI.toFloat())
            this[P.TILT] = 0.03f * (1f - s)
        }
    }
}

private fun FloatArray.applyWakeUpScene(t: Float) {
    if (t < 0.45f) {
        this[P.LID] = 0.35f * (1f - t / 0.45f)
        this[P.HEIGHT] = 0.28f + 0.26f * (t / 0.45f)
    } else if (t < 1.1f) {
        val w = (t - 0.45f) / 0.65f
        this[P.HEIGHT] = 0.56f + 0.06f * sin(w * PI.toFloat())
        this[P.WIDTH] = 0.35f
        this[P.LIFT] = -0.035f * sin(w * PI.toFloat())
        this[P.TILT] = sin(w * PI.toFloat() * 3f) * 0.085f * (1f - w)
        this[P.ASYM_SIZE] = 0.08f * (1f - w)
    }
}

/** Per-eye eyelid closure contributed by an active micro-scene. */
internal fun sceneShutEye(active: ActiveScene, side: Int): Float = when (active.scene) {
    FaceScene.Wink -> if (side > 0) winkCurve(active.time / active.duration) * 0.96f else 0f

    FaceScene.WakeUp -> {
        val t = active.time
        when {
            t < 0.28f -> 0.85f * (1f - t / 0.28f)

            t > 0.32f && t < 0.56f -> faceBlink((t - 0.32f) * 1.35f)

            t > 0.58f && t < 0.82f && side > 0 -> faceBlink((t - 0.58f) * 1.5f)

            else -> 0f
        }
    }

    FaceScene.Yawn -> if (active.time > 1.35f && active.time < 1.95f) {
        faceBlink((active.time - 1.35f) * 0.72f)
    } else {
        0f
    }

    FaceScene.Impatient, FaceScene.Firefly -> 0f
}

private fun winkCurve(p: Float): Float = when {
    p < 0.14f -> (p / 0.14f).pow(2)

    p < 0.62f -> 1f

    else -> (1f - (p - 0.62f) / 0.38f).pow(2.5f)
}

internal fun computeFirefly(active: ActiveScene): FireflyPos? {
    if (active.scene != FaceScene.Firefly) return null
    val p = active.time / active.duration
    val fx = -0.78f + p * 1.56f
    val fy = -0.34f + sin(p * PI.toFloat() * 2.2f) * 0.14f - sin(p * PI.toFloat()) * 0.08f
    val fa = when {
        p < 0.15f -> p / 0.15f

        p > 0.80f -> (1f - p) / 0.20f

        else -> 1f
    }
    return FireflyPos(fx, fy, fa)
}

internal fun computeBreathRing(active: ActiveScene): BreathRing? {
    val t = active.time
    return if (active.scene == FaceScene.Yawn && t > 0.34f && t < 1.32f) {
        val yp = (t - 0.34f) / 0.98f
        BreathRing(0.22f + yp * 0.65f, sin(yp * PI.toFloat()) * 0.55f)
    } else {
        null
    }
}

/** Snapshot passed to [FaceAutoDirector.tick] each physics step. */
internal data class DirectorTick(
    val look: FaceLook,
    val since: Float,
    val activeVariant: FaceVariant,
    val forcedVariant: FaceVariant?,
    val hasScene: Boolean
)

/** Coordinates automatic variant rotation and rare spontaneous moments while expressive. */
internal class FaceAutoDirector {
    private var failedIndex = 0
    private var sleepyIndex = 0
    private var asleepIndex = 0
    private var hasSeenFailed = false
    private var hasSeenSleepy = false
    private var hasSeenAsleep = false
    private var busyBurstVariant: FaceVariant? = null
    private var busyBurstLeft = 0f
    private var nextAutoMoment = 12f
    private var yawnPlayedInSleep = false

    fun onShow(next: FaceLook, forcedVariant: FaceVariant?) {
        if (next == FaceLook.Asleep) yawnPlayedInSleep = false
        if (next != FaceLook.Busy || forcedVariant != null) {
            busyBurstVariant = null
            busyBurstLeft = 0f
        }
        if (forcedVariant == null) advanceRotation(next)
        nextAutoMoment = if (next == FaceLook.Waiting) 9.5f else 12f
    }

    fun resolveVariant(
        look: FaceLook,
        since: Float,
        doneFeel: FaceDoneFeel,
        forcedVariant: FaceVariant?,
        expressive: Boolean
    ): FaceVariant {
        if (!expressive) return FaceVariant.First
        if (forcedVariant != null) return forcedVariant
        return when (look) {
            FaceLook.Done -> doneVariant(doneFeel)

            FaceLook.Busy -> busyBurstVariant ?: FaceVariant.First

            FaceLook.Waiting -> waitingVariant(since)

            FaceLook.Failed -> FaceVariant.entries[failedIndex]

            FaceLook.Sleepy -> FaceVariant.entries[(sleepyIndex + (since / SLEEPY_ROTATE_SECONDS).toInt()) % 3]

            FaceLook.Asleep -> FaceVariant.entries[asleepIndex]
        }
    }

    fun tick(
        dt: Float,
        state: DirectorTick,
        random: Random,
        onTriggerScene: (FaceScene) -> Unit,
        onRing: () -> Unit
    ) {
        if (busyBurstLeft > 0f) {
            busyBurstLeft -= dt
            if (busyBurstLeft <= 0f) busyBurstVariant = null
        }
        if (state.look == FaceLook.Asleep && state.activeVariant == FaceVariant.First && !yawnPlayedInSleep) {
            if (state.since > DODO_SECONDS - 2.3f) {
                yawnPlayedInSleep = true
                onTriggerScene(FaceScene.Yawn)
                return
            }
        }
        if (state.look == FaceLook.Busy && state.activeVariant == FaceVariant.Second) {
            val cy = state.since % EUREKA_CYCLE
            if (cy > 0.16f && cy < 0.20f) onRing()
        }
        if (state.hasScene) return
        nextAutoMoment -= dt
        if (nextAutoMoment <= 0f) {
            pickMoment(state, random, onTriggerScene, onRing)
        }
    }

    private fun pickMoment(
        state: DirectorTick,
        random: Random,
        onTriggerScene: (FaceScene) -> Unit,
        onRing: () -> Unit
    ) {
        when {
            state.look == FaceLook.Busy && state.forcedVariant == null -> {
                val roll = random.nextFloat()
                when {
                    roll < 0.35f -> onTriggerScene(FaceScene.Firefly)

                    roll < 0.55f -> onTriggerScene(FaceScene.Wink)

                    roll < 0.80f -> {
                        busyBurstVariant = FaceVariant.Second
                        busyBurstLeft = 2.0f
                        onRing()
                    }

                    else -> {
                        busyBurstVariant = FaceVariant.Third
                        busyBurstLeft = 5.0f
                    }
                }
                nextAutoMoment = 18f + random.nextFloat() * 14f
            }

            state.look == FaceLook.Waiting && state.activeVariant == FaceVariant.First -> {
                onTriggerScene(FaceScene.Impatient)
                nextAutoMoment = 14f + random.nextFloat() * 8f
            }

            state.look == FaceLook.Sleepy && state.activeVariant == FaceVariant.First -> {
                onTriggerScene(FaceScene.Yawn)
                nextAutoMoment = 12f + random.nextFloat() * 8f
            }

            else -> nextAutoMoment = 12f + random.nextFloat() * 10f
        }
    }

    private fun advanceRotation(next: FaceLook) {
        when (next) {
            FaceLook.Failed -> {
                if (hasSeenFailed) failedIndex = (failedIndex + 1) % 3 else hasSeenFailed = true
            }

            FaceLook.Sleepy -> {
                if (hasSeenSleepy) sleepyIndex = (sleepyIndex + 1) % 3 else hasSeenSleepy = true
            }

            FaceLook.Asleep -> {
                if (hasSeenAsleep) asleepIndex = (asleepIndex + 1) % 3 else hasSeenAsleep = true
            }

            FaceLook.Busy, FaceLook.Waiting, FaceLook.Done -> Unit
        }
    }

    private fun doneVariant(feel: FaceDoneFeel): FaceVariant = when (feel) {
        FaceDoneFeel.Quick -> FaceVariant.First

        FaceDoneFeel.Sprint -> FaceVariant.Second

        FaceDoneFeel.Relief -> FaceVariant.Third
    }

    private fun waitingVariant(since: Float): FaceVariant = when {
        since < WAIT_ESCALATE_SECONDS -> FaceVariant.First

        (((since - WAIT_ESCALATE_SECONDS) / WAIT_ROTATE_SECONDS).toInt() % 2 == 0) -> FaceVariant.Second

        else -> FaceVariant.Third
    }
}
