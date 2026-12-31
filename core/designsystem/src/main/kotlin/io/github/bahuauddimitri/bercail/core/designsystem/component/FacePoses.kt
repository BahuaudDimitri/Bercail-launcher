@file:Suppress("MagicNumber") // Tuned Loona × Disney pose targets in face units from the face bench.

package io.github.bahuauddimitri.bercail.core.designsystem.component

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/** Emotional tone of a finished session, mirroring the domain history. */
internal enum class FaceDoneFeel { Quick, Sprint, Relief }

/** Three distinct animations per mood (A, B, C on the face bench). */
internal enum class FaceVariant { First, Second, Third }

/** Short spontaneous micro-scenes layered on top of a mood. */
internal enum class FaceScene { Yawn, WakeUp, Impatient, Firefly, Wink }

/** Inputs for computing the target pose of a busy face. */
internal data class BusyPoseInput(
    val variant: FaceVariant,
    val work: FaceWork,
    val since: Float,
    val workT: Float,
    val glanceX: Float,
    val expressive: Boolean
)

/** The parts of a pose, each one moved by its own spring. */
internal object P {
    const val WIDTH = 0
    const val HEIGHT = 1
    const val LID = 2
    const val SLANT = 3
    const val CHEEK = 4
    const val X = 5
    const val Y = 6
    const val ASYMMETRY = 7
    const val TILT = 8
    const val LIFT = 9
    const val RED = 10
    const val GREEN = 11
    const val BLUE = 12
    const val ASYM_LID = 13
    const val ASYM_CHEEK = 14
    const val ASYM_SIZE = 15
    const val BLUSH = 16
    const val CONVERGE = 17
    const val SIZE = 18
}

internal val REST = floatArrayOf(
    0.37f, 0.52f, 0.06f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f
)

/** From the middle of the face to the middle of each eye. */
internal const val EYE_OFFSET = 31 * FACE_PITCH
internal const val BIGGER = 1.25f
internal const val CROUCH = 0.22f
internal const val SPRINT_CROUCH = 0.26f
internal const val SAD_FROM = 1.4f
internal const val SIGN_CYCLE = 7f
internal const val ASLEEP_HEIGHT = 0.065f
internal const val AURORA_DODO_SECONDS = 1.8f

/** Target pose for [FaceLook.Busy]: zen focus, eureka jump, or musical groove. */
internal fun FloatArray.applyBusyPose(input: BusyPoseInput) {
    val cy = input.since % 5.2f
    when {
        input.expressive && input.variant == FaceVariant.Second && cy < 0.18f -> {
            val c = cy / 0.18f
            this[P.HEIGHT] = 0.52f * (1f - 0.16f * c)
            this[P.WIDTH] = 0.37f * (1f + 0.10f * c)
            this[P.LIFT] = 0.045f * c
        }

        input.expressive && input.variant == FaceVariant.Second && cy < 1.65f -> {
            val e = sin(((cy - 0.18f) / 1.47f).coerceIn(0f, 1f) * PI.toFloat())
            this[P.HEIGHT] = 0.52f * (1f + 0.18f * e)
            this[P.WIDTH] = 0.38f
            this[P.LID] = 0f
            this[P.LIFT] = -0.08f * e
            this[P.CHEEK] = 0.35f * e
            this[P.TILT] = -0.055f * e
            this[P.Y] = -0.04f * e
        }

        input.expressive && input.variant == FaceVariant.Third -> {
            this[P.HEIGHT] = 0.44f
            this[P.LID] = 0.08f
            this[P.CHEEK] = 0.32f
            this[P.TILT] = sin(input.since * 2.4f) * 0.11f
            this[P.LIFT] = -abs(sin(input.since * 2.4f)) * 0.045f
            this[P.X] = sin(input.since * 1.2f) * 0.07f
            this[P.Y] = -0.01f
        }

        else -> applyBusyBase(input)
    }
}

private fun FloatArray.applyBusyBase(input: BusyPoseInput) {
    val t = input.workT
    when (input.work) {
        FaceWork.Read -> {
            this[P.HEIGHT] = 0.4f
            this[P.LID] = 0.1f
            val line = (t * 0.75f) % 1f
            this[P.X] = if (line < 0.82f) {
                -0.18f + floor(line / 0.82f * 6f) / 5f * 0.36f
            } else {
                0.18f - (line - 0.82f) / 0.18f * 0.36f
            }
            this[P.Y] = -0.03f + (floor(t * 0.75f) % 3f) * 0.04f
            if (input.expressive) this[P.TILT] = this[P.X] * 0.18f
        }

        FaceWork.Think -> {
            this[P.X] = 0.12f + sin(t * 1.1f) * 0.05f + input.glanceX * 0.4f
            this[P.Y] = -0.07f + sin(t * 1.7f) * 0.02f
            this[P.ASYMMETRY] = 0.32f
            this[P.TILT] = -0.05f
            if (input.expressive) this[P.ASYM_LID] = 0.09f
        }

        FaceWork.Code -> {
            this[P.HEIGHT] = 0.44f
            this[P.LID] = 0.26f
            this[P.SLANT] = 0.08f
            this[P.Y] = 0.03f + abs(sin(input.since * 11f)) * 0.02f * BIGGER
            this[P.X] = sin(input.since * 2.2f) * 0.06f * BIGGER
            if (input.expressive) {
                this[P.ASYM_LID] = 0.08f
                this[P.TILT] = sin(input.since * 1.6f) * 0.035f
            }
        }
    }
}

/** Target pose for [FaceLook.Waiting]: curious tilt, eager double hop, or cute pout. */
internal fun FloatArray.applyWaitingPose(
    variant: FaceVariant,
    t: Float,
    glanceX: Float,
    glanceY: Float,
    expressive: Boolean
) {
    this[P.WIDTH] = 0.38f
    this[P.HEIGHT] = 0.46f
    this[P.LID] = 0f
    this[P.X] = glanceX
    this[P.Y] = -0.03f + glanceY
    if (!expressive) return
    when (variant) {
        FaceVariant.First -> {
            this[P.TILT] = 0.09f + sin(t * 0.65f) * 0.025f
            this[P.ASYM_SIZE] = 0.14f
            this[P.ASYM_LID] = -0.04f
        }

        FaceVariant.Second -> {
            val cy = t % 2.8f
            if (cy < 0.72f) this[P.LIFT] = -abs(sin(cy / 0.72f * PI.toFloat() * 2f)) * 0.075f
            this[P.X] = sin(t * 2.2f) * 0.13f
            this[P.TILT] = sin(t * 2.2f) * 0.08f
            this[P.HEIGHT] = 0.50f
        }

        FaceVariant.Third -> {
            this[P.HEIGHT] = 0.40f
            this[P.LID] = 0.24f
            this[P.SLANT] = 0.17f
            this[P.X] = sin(t * 1.1f) * 0.07f
            this[P.TILT] = -this[P.X] * 0.9f
            this[P.BLUSH] = 0.45f
        }
    }
}

/** Target pose for [FaceLook.Done]: classic jump, quick nod, full sprint celebration, or relief sigh. */
internal fun FloatArray.applyDonePose(variant: FaceVariant, t: Float, expressive: Boolean) {
    when {
        !expressive -> {
            this[P.CHEEK] = 0.6f
            applyCrouchOrJump(t, sprint = false) { j ->
                this[P.LIFT] = -abs(sin(j * 6f)) * 0.1f * BIGGER * max(0f, 1f - j / 1.2f)
            }
        }

        variant == FaceVariant.First -> {
            this[P.CHEEK] = 0.50f
            this[P.ASYM_CHEEK] = 0.28f
            this[P.TILT] = -0.06f * max(0f, 1f - t / 1.4f)
            if (t < 0.35f) {
                this[P.LIFT] = 0.03f * sin(t / 0.35f * PI.toFloat())
            } else if (t < 0.65f) {
                this[P.LIFT] = -0.018f * sin((t - 0.35f) / 0.30f * PI.toFloat())
            }
        }

        variant == FaceVariant.Third -> {
            this[P.BLUSH] = if (t > 0.45f) 0.55f else 0f
            if (t < 0.55f) {
                val s = sin(t / 0.55f * PI.toFloat())
                this[P.LID] = 0.34f
                this[P.SLANT] = -0.10f
                this[P.LIFT] = 0.035f * s
                this[P.HEIGHT] *= 1f - 0.14f * s
                this[P.WIDTH] *= 1f + 0.08f * s
                this[P.TILT] = -0.06f * s
            } else {
                this[P.CHEEK] = 0.68f
                this[P.LID] = 0.08f
                this[P.TILT] = 0.04f * sin((t - 0.55f) * 1.4f) * max(0f, 1f - (t - 0.55f) / 2f)
            }
        }

        else -> {
            this[P.CHEEK] = 0.86f
            this[P.BLUSH] = 0.92f
            applyCrouchOrJump(t, sprint = true) { j ->
                this[P.LIFT] = -abs(sin(j * 6.4f)) * 0.145f * max(0f, 1f - j / 1.45f)
                this[P.TILT] = sin(j * 5.2f) * 0.07f * max(0f, 1f - j / 1.4f)
            }
        }
    }
}

private fun FloatArray.applyCrouchOrJump(t: Float, sprint: Boolean, onJump: (Float) -> Unit) {
    val crouch = if (sprint) SPRINT_CROUCH else CROUCH
    if (t < crouch) {
        val c = t / crouch
        val dip = if (sprint) 0.075f else 0.05f * BIGGER
        val squash = if (sprint) 0.22f else 0.12f * BIGGER
        val widen = if (sprint) 0.13f else 0.06f * BIGGER
        this[P.LIFT] = dip * sin(c * PI.toFloat() / 2f)
        this[P.HEIGHT] *= 1f - squash * c
        this[P.WIDTH] *= 1f + widen * c
    } else {
        onJump(t - crouch)
    }
}

/** Target pose for [FaceLook.Failed]: shake + heavy lids, dizzy cartoon orbit, or startled oops. */
internal fun FloatArray.applyFailedPose(variant: FaceVariant, t: Float, expressive: Boolean) {
    when {
        !expressive || variant == FaceVariant.First -> {
            this[P.HEIGHT] = 0.42f
            this[P.LID] = 0.2f
            this[P.X] = sin(t * 34f) * 0.06f * BIGGER * max(0f, 1f - t / 0.5f)
            if (t > SAD_FROM) {
                this[P.LID] = 0.38f
                this[P.SLANT] = -0.22f
                this[P.Y] = 0.04f
                this[P.HEIGHT] = 0.4f
                if (expressive) this[P.TILT] = -0.055f
            }
        }

        variant == FaceVariant.Second -> {
            val cy = t % SIGN_CYCLE
            if (cy < 2.2f) {
                this[P.HEIGHT] = 0.46f
                this[P.LID] = 0.06f
                this[P.TILT] = sin(cy * 4.2f) * 0.12f
                this[P.ASYM_SIZE] = sin(cy * 6.0f) * 0.14f
            } else {
                this[P.HEIGHT] = 0.40f
                this[P.LID] = 0.34f
                this[P.SLANT] = -0.18f
                this[P.TILT] = 0.06f
            }
        }

        else -> if (t < 0.45f) {
            this[P.HEIGHT] = 0.60f
            this[P.WIDTH] = 0.42f
            this[P.LID] = 0f
            this[P.LIFT] = -0.075f
            this[P.ASYM_SIZE] = 0.24f
        } else {
            this[P.HEIGHT] = 0.38f
            this[P.WIDTH] = 0.35f
            this[P.LID] = 0.36f
            this[P.SLANT] = -0.22f
            this[P.LIFT] = 0.04f
            this[P.TILT] = 0.08f
        }
    }
}

/** Target pose for [FaceLook.Sleepy]: half-closed yawn base, nodding off, or dreamy inward converge. */
internal fun FloatArray.applySleepyPose(
    variant: FaceVariant,
    t: Float,
    glanceX: Float,
    glanceY: Float,
    expressive: Boolean
) {
    when {
        !expressive || variant == FaceVariant.First -> {
            this[P.HEIGHT] = 0.34f
            this[P.LID] = 0.42f
            this[P.X] = glanceX * 0.5f
            this[P.Y] = 0.05f + glanceY * 0.5f + sin(t * 0.9f) * 0.01f
            if (expressive) this[P.TILT] = sin(t * 0.55f) * 0.05f
        }

        variant == FaceVariant.Second -> {
            val cy = t % 3.4f
            when {
                cy < 2.2f -> {
                    val s = faceEase(cy / 2.2f)
                    this[P.HEIGHT] = 0.44f - 0.12f * s
                    this[P.LID] = 0.18f + 0.60f * s
                    this[P.Y] = 0.02f + 0.11f * s
                    this[P.TILT] = 0.10f * s
                }

                cy < 2.55f -> {
                    this[P.HEIGHT] = 0.58f
                    this[P.WIDTH] = 0.39f
                    this[P.LID] = 0f
                    this[P.LIFT] = -0.06f
                    this[P.Y] = -0.02f
                    this[P.TILT] = 0f
                }

                else -> {
                    this[P.HEIGHT] = 0.40f
                    this[P.LID] = 0.34f
                    this[P.Y] = 0.03f
                }
            }
        }

        else -> {
            this[P.HEIGHT] = 0.38f
            this[P.LID] = 0.52f
            this[P.CONVERGE] = 0.065f
            this[P.X] = sin(t * 0.7f) * 0.06f
            this[P.Y] = 0.06f + sin(t * 1.1f) * 0.015f
            this[P.TILT] = sin(t * 0.45f) * 0.06f
        }
    }
}

/** Target pose for [FaceLook.Asleep]: calm thin line, fleeting dream smile, or quick aurora curl. */
internal fun FloatArray.applyAsleepPose(variant: FaceVariant, t: Float, expressive: Boolean) {
    this[P.HEIGHT] = ASLEEP_HEIGHT
    this[P.LID] = 0f
    this[P.Y] = 0.1f + sin(t * 1.3f) * 0.02f
    if (expressive && variant == FaceVariant.Second) {
        val smile = max(0f, sin(t * 0.85f))
        this[P.CHEEK] = 0.42f * smile
        this[P.BLUSH] = 0.45f * (0.4f + 0.6f * smile)
        this[P.TILT] = sin(t * 0.6f) * 0.04f
    }
}
