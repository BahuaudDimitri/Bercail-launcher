@file:Suppress("MagicNumber") // Safe-zone layouts, hit detection, and pure time-based flat-geometric choreography.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

internal const val NO_TAP = -100f

internal enum class PondHit { None, Duck, Frog }

internal enum class FrogMode { Sleep, Awake, Jump, Tongue, Kick }

internal data class SpotPose(val x: Float, val y: Float, val deg: Float)

internal data class PondSpotLayout(val duck: SpotPose, val frog: SpotPose)

internal data class FrogPose(
    val cx: Float,
    val cy: Float,
    val facingDeg: Float,
    val mode: FrogMode,
    val jumpArc: Float = 0f,
    val tongueProgress: Float = 0f,
    val tongueTipX: Float = 0f,
    val tongueTipY: Float = 0f,
    val padIndex: Int = 0
)

internal data class DuckPose(
    val cx: Float,
    val cy: Float,
    val headingDeg: Float,
    val headTurnDeg: Float,
    val waddleRollDeg: Float,
    val stepPhase: Float,
    val flapProgress: Float = 0f,
    val splashProgress: Float = -1f,
    val sleeping: Boolean = false
)

internal data class InsectPose(val cx: Float, val cy: Float, val headingDeg: Float)

private val SAFE_SPOTS = listOf(
    PondSpotLayout(SpotPose(0.44f, 0.47f, -10f), SpotPose(0.25f, 0.56f, 12f)),
    PondSpotLayout(SpotPose(0.30f, 0.42f, 14f), SpotPose(0.53f, 0.52f, -14f)),
    PondSpotLayout(SpotPose(0.50f, 0.60f, -18f), SpotPose(0.30f, 0.48f, 8f)),
    PondSpotLayout(SpotPose(0.38f, 0.36f, 6f), SpotPose(0.58f, 0.43f, -12f)),
    PondSpotLayout(SpotPose(0.27f, 0.58f, 20f), SpotPose(0.48f, 0.65f, -6f)),
    PondSpotLayout(SpotPose(0.55f, 0.44f, -8f), SpotPose(0.36f, 0.38f, 16f))
)

private const val RAD_TO_DEG = (180.0 / PI).toFloat()
private const val FROG_CYCLE_SEC = 20f
private const val JUMP_DURATION = 0.72f
private const val TONGUE_DURATION = 0.52f
private const val DUCK_FLAP_DURATION = 0.90f

internal fun spotLayoutAt(spotIndex: Int): PondSpotLayout =
    SAFE_SPOTS[((spotIndex % SAFE_SPOTS.size) + SAFE_SPOTS.size) % SAFE_SPOTS.size]

internal fun pondHitAt(normX: Float, normY: Float, spotIndex: Int): PondHit {
    if (normX < 0f || normY < 0f) return PondHit.None
    val spot = spotLayoutAt(spotIndex)
    val duckDist = hypot((normX - spot.duck.x).toDouble(), ((normY - spot.duck.y) * 2f).toDouble())
    val frogDist = hypot((normX - spot.frog.x).toDouble(), ((normY - spot.frog.y) * 2f).toDouble())
    return when {
        duckDist <= 0.14 -> PondHit.Duck
        frogDist <= 0.11 -> PondHit.Frog
        else -> PondHit.None
    }
}

internal fun insectPoseAt(t: Float, comp: PondComposition): InsectPose {
    val targets = if (comp.pads.size > 1) comp.pads.drop(1) else comp.pads
    if (targets.isEmpty()) return InsectPose(0.5f, 0.4f, 0f)
    val seg = t / 3.4f
    val idx = floor(seg).toInt()
    val local = seg - idx
    val from = targets[((idx % targets.size) + targets.size) % targets.size]
    val to = targets[(((idx + 2) % targets.size) + targets.size) % targets.size]
    val travel = (local / 0.38f).coerceIn(0f, 1f)
    val eased = travel * travel * (3f - 2f * travel)
    val cx = from.cx + (to.cx - from.cx) * eased + sin(t * 2.1f) * 0.024f + 0.04f
    val cy = from.cy + (to.cy - from.cy) * eased + cos(t * 1.7f) * 0.016f - 0.02f
    val ang = atan2((to.cy - from.cy).toDouble(), (to.cx - from.cx).toDouble()).toFloat() * RAD_TO_DEG
    return InsectPose(cx.coerceIn(0.14f, 0.72f), cy.coerceIn(0.24f, 0.70f), ang + 90f)
}

internal fun frogPoseAt(frame: PondFrame, comp: PondComposition, biome: PondBiomeSpec): FrogPose {
    val pads = comp.pads
    val home = pads.first()
    val alt = pads.getOrElse(1) { home }
    val t = frame.seconds
    val tapAge = t - frame.frogTapAt
    val duckTapAge = t - frame.duckTapAt
    val cycle = ((t % FROG_CYCLE_SEC) + FROG_CYCLE_SEC) % FROG_CYCLE_SEC
    return when {
        tapAge in 0f..JUMP_DURATION ->
            jumpFrogBetween(home, alt, tapAge / JUMP_DURATION, toIndex = 1)

        biome.sleep ->
            FrogPose(home.cx, home.cy, -10f, FrogMode.Sleep, padIndex = 0)

        duckTapAge in 0f..2.2f ->
            FrogPose(home.cx, home.cy, 12f, FrogMode.Awake, padIndex = 0)

        cycle in 4.0f..(4.0f + JUMP_DURATION) ->
            jumpFrogBetween(home, alt, (cycle - 4.0f) / JUMP_DURATION, toIndex = 1)

        cycle in (4.0f + JUMP_DURATION)..7.2f ->
            FrogPose(alt.cx, alt.cy, 10f, FrogMode.Awake, padIndex = 1)

        cycle in 7.2f..(7.2f + JUMP_DURATION) ->
            jumpFrogBetween(alt, home, (cycle - 7.2f) / JUMP_DURATION, toIndex = 0)

        cycle in 10.0f..(10.0f + TONGUE_DURATION) -> {
            val ins = insectPoseAt(t, comp)
            val ang = atan2((ins.cy - home.cy).toDouble(), (ins.cx - home.cx).toDouble()).toFloat()
            val progress = (cycle - 10.0f) / TONGUE_DURATION
            FrogPose(
                cx = home.cx,
                cy = home.cy,
                facingDeg = ang * RAD_TO_DEG + 90f,
                mode = FrogMode.Tongue,
                tongueProgress = sin(progress * PI).toFloat(),
                tongueTipX = home.cx + cos(ang) * 0.12f,
                tongueTipY = home.cy + sin(ang) * 0.06f,
                padIndex = 0
            )
        }

        biome.isWater && cycle in 13.5f..17.2f -> FrogPose(
            cx = home.cx - home.radiusNorm * 0.85f,
            cy = home.cy + home.radiusNorm * 0.25f,
            facingDeg = -42f,
            mode = FrogMode.Kick,
            padIndex = 0
        )

        else -> FrogPose(home.cx, home.cy, -11f + sin(t * 0.4f) * 4f, FrogMode.Sleep, padIndex = 0)
    }
}

private fun jumpFrogBetween(from: PondPad, to: PondPad, rawU: Float, toIndex: Int): FrogPose {
    val u = rawU.coerceIn(0f, 1f)
    val eased = if (u < 0.5f) 2f * u * u else 1f - (-2f * u + 2f) * (-2f * u + 2f) / 2f
    val cx = from.cx + (to.cx - from.cx) * eased
    val cy = from.cy + (to.cy - from.cy) * eased
    val ang = atan2((to.cy - from.cy).toDouble(), (to.cx - from.cx).toDouble()).toFloat() * RAD_TO_DEG + 90f
    return FrogPose(
        cx = cx,
        cy = cy,
        facingDeg = ang,
        mode = FrogMode.Jump,
        jumpArc = sin(u * PI).toFloat(),
        padIndex = if (u > 0.5f) toIndex else 0
    )
}

internal fun duckPoseAt(
    frame: PondFrame,
    comp: PondComposition,
    biome: PondBiomeSpec,
    frogX: Float,
    frogY: Float
): DuckPose {
    val t = frame.seconds
    val spot = spotLayoutAt(frame.spotIndex)
    val tapAge = t - frame.duckTapAt
    val cyclePos = ((t % 9.0f) + 9.0f) % 9.0f
    val flapU = when {
        tapAge in 0f..DUCK_FLAP_DURATION -> tapAge / DUCK_FLAP_DURATION
        !biome.sleep && cyclePos in 5.2f..(5.2f + DUCK_FLAP_DURATION) -> (cyclePos - 5.2f) / DUCK_FLAP_DURATION
        else -> -1f
    }
    val sleeping = biome.sleep && flapU < 0f
    val pos = computeDuckPosition(t, spot, comp, biome, sleeping)
    val headingRad = pos.third
    val toFrog = atan2((frogY - pos.second).toDouble(), (frogX - pos.first).toDouble()).toFloat() - headingRad
    val headTurn = (normalizeAngle(toFrog) * 0.35f + sin(t * 1.2f) * 0.10f).coerceIn(-0.42f, 0.42f)
    val stepSpeed = when {
        sleeping -> 1.8f
        biome.isWater -> 8.5f + if (flapU >= 0f) 9f else 0f
        else -> 7.5f + if (flapU >= 0f) 6f else 0f
    }
    val stepPhase = t * stepSpeed
    val waddleAmp = if (sleeping) {
        1.5f
    } else if (biome.isWater) {
        3.2f
    } else {
        6.0f
    }
    return DuckPose(
        cx = pos.first.coerceIn(0.16f, 0.68f),
        cy = pos.second.coerceIn(0.28f, 0.72f),
        headingDeg = headingRad * RAD_TO_DEG + 90f,
        headTurnDeg = headTurn * RAD_TO_DEG,
        waddleRollDeg = sin(stepPhase) * waddleAmp,
        stepPhase = stepPhase,
        flapProgress = if (flapU >= 0f) sin(flapU * PI).toFloat() else 0f,
        splashProgress = flapU,
        sleeping = sleeping
    )
}

private fun computeDuckPosition(
    t: Float,
    spot: PondSpotLayout,
    comp: PondComposition,
    biome: PondBiomeSpec,
    sleeping: Boolean
): Triple<Float, Float, Float> {
    val home = comp.pads.first()
    val anchorX = spot.duck.x.coerceIn(0.28f, 0.56f)
    val anchorY = spot.duck.y.coerceIn(0.38f, 0.60f)
    return when {
        sleeping -> Triple(
            (home.cx + 0.16f).coerceIn(0.22f, 0.66f),
            (home.cy + 0.055f).coerceIn(0.32f, 0.70f),
            -135f / RAD_TO_DEG
        )

        biome.isWater -> {
            val angle = t * 0.24f + spot.duck.deg * 0.05f
            val rx = 0.095f
            val ry = 0.072f
            val cx = anchorX + cos(angle) * rx
            val cy = anchorY + sin(angle) * ry
            Triple(cx, cy, atan2((cos(angle) * ry).toDouble(), (-sin(angle) * rx).toDouble()).toFloat())
        }

        else -> {
            val seg = t / 4.2f
            val idx = floor(seg).toInt()
            val local = seg - idx
            val walk = ((local - 0.35f) / 0.65f).coerceIn(0f, 1f)
            val eased = walk * walk * (3f - 2f * walk)
            val pts = listOf(
                anchorX to anchorY,
                (anchorX + 0.08f) to (anchorY - 0.05f),
                (anchorX - 0.06f) to (anchorY + 0.05f)
            )
            val a = pts[((idx % pts.size) + pts.size) % pts.size]
            val b = pts[(((idx + 1) % pts.size) + pts.size) % pts.size]
            val cx = a.first + (b.first - a.first) * eased
            val cy = a.second + (b.second - a.second) * eased
            val ang = atan2((b.second - a.second).toDouble(), (b.first - a.first).toDouble()).toFloat()
            Triple(cx, cy, ang)
        }
    }
}

private fun normalizeAngle(raw: Float): Float {
    var a = raw
    val pi = PI.toFloat()
    while (a > pi) a -= 2f * pi
    while (a < -pi) a += 2f * pi
    return a
}
