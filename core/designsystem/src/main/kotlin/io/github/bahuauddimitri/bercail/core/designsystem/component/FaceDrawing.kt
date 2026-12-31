@file:Suppress("MagicNumber") // Shapes, springs and timings tuned on the « Banc d'essai du visage », in face units.

package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * The companion's face, as the « Banc d'essai du visage » plays it: two eyes lit on a matrix of dots, which live
 * (springs that overshoot, glances, blinks, breath) and turn into a sign for a few seconds when there is something
 * to tell, their dots flying one by one to it. Everything here is measured in face units: 1 is the height of the
 * face, the origin is its middle, y goes down. Time is in seconds.
 */

/** Distance between two dots of the matrix. */
internal const val FACE_PITCH = 0.0143f

/** The face is 2.1 times as wide as it is high. */
internal const val FACE_RATIO = 2.1f

/** The face plays a little faster than the prototype, as tuned on the phone. */
private const val SPEED = 1.08f

/** Where the witnesses of the sessions stand, in dots under the middle of the face. */
internal const val PIPS_ROW = 29

/** What the face is about. */
internal enum class FaceLook(val leftSign: FaceSign?, val rightSign: FaceSign?) {
    /** At work: it reads, thinks, then types, in turn. */
    Busy(null, null),

    /** Waiting for an answer: it looks around, then the left eye turns into a question mark. */
    Waiting(FaceSign.Ask, null),

    /** Done: it crouches, jumps with a smile and confetti, then shows a check. */
    Done(FaceSign.Check, null),

    /** Broken: a shake, two crosses, then heavy lids. */
    Failed(FaceSign.Cross, FaceSign.Cross),

    /** No news for a while: half-closed eyes that drift. */
    Sleepy(null, null),

    /**
     * Nothing to do: for a few seconds « Il dort » of the mock-up (shut eyes in a thin line that sways, Zs rising),
     * then the line curls into a sphere of dots that turns slowly until the next news. Dimmed.
     */
    Asleep(null, null)
}

/** What a busy face does, in turn. */
internal enum class FaceWork { Read, Think, Code }

/** One lit dot: where, in face units, its radius and its colour. */
internal data class FaceDot(val x: Float, val y: Float, val radius: Float, val color: Color)

/** A soft light behind the eyes, which the matrix shows through its dots: a disc, or a ring from [inner]. */
internal data class FaceGlow(val x: Float, val y: Float, val radius: Float, val inner: Float, val alpha: Float)

/** The colours of the face: accent, mint when done, coral when broken, white for waiting, rose blush, gold stars. */
internal data class FaceColors(
    val accent: Color,
    val done: Color = Color(0xFF9FD8C4),
    val failed: Color = Color(0xFFF2A49A),
    val waiting: Color = Color.White,
    val blush: Color = Color(0xFFF7A8B8),
    val gold: Color = Color(0xFFFFE894)
)

/** The signs an eye can turn into: drawings whose squares are each drawn by 3 × 3 dots. */
internal enum class FaceSign(rows: List<String>) {
    Ask(
        listOf(
            "...#####...", "..#######..", "..##...##..", ".......##..",
            "......###..", ".....###...", ".....##....", ".....##....",
            "...........", ".....##....", ".....##...."
        )
    ),
    Check(
        listOf(
            "...........", ".........##", "........###", ".......###.",
            "##....###..", "###..###...", ".######....", "..####.....",
            "...##......", "...........", "..........."
        )
    ),
    Cross(
        listOf(
            "##.......##", "###.....###", ".###...###.", "..###.###..",
            "...#####...", "....###....", "...#####...", "..###.###..",
            ".###...###.", "###.....###", "##.......##"
        )
    ),
    Two(listOf(".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####")),
    Three(listOf("#####", "...#.", "..#..", "...#.", "....#", "#...#", ".###.")),
    Four(listOf("...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#.")),
    Five(listOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###.")),
    Six(listOf("..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."))
    ;

    /** The dots of the sign, around the middle of the eye. */
    val dots: List<Pair<Float, Float>> = buildList {
        val width = rows[0].length * SIGN_SCALE
        val height = rows.size * SIGN_SCALE
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (rows[y / SIGN_SCALE][x / SIGN_SCALE] == '#') {
                    add((x - width / 2) * FACE_PITCH to (y - height / 2) * FACE_PITCH)
                }
            }
        }
    }

    companion object {
        /** The number the right eye shows when [count] sessions wait, from 2 to 6; none otherwise. */
        fun count(count: Int): FaceSign? = listOf(Two, Three, Four, Five, Six).getOrNull(count - 2)
    }
}

private const val SIGN_SCALE = 3

/** Springs: firm and a little bouncy for the shape (they overshoot by about a tenth), softer for the colour. */
private const val STIFFNESS = 200f
private const val DAMPING = 16f
private const val COLOR_STIFFNESS = 50f
private const val COLOR_DAMPING = 14f

/** The physics runs in small steps whatever the frame rate, so that 20 frames per second keep the same springs. */
private const val STEP = 1f / 120

/** A look that has a sign pinches its eyes, then shows the sign between these two moments of each cycle. */
private const val PINCH_FROM = 0.8f
private const val SIGN_FROM = 1.1f
private const val SIGN_UNTIL = 5.3f
private const val MORPH_IN = 0.75f
private const val MORPH_OUT = 0.6f

/** A blink closes fast, holds, and opens slowly (Disney Research, « Modeling and Animating Eye Blinks »). */
private const val BLINK_CLOSE = 0.08f
private const val BLINK_HOLD = 0.03f
private const val BLINK_OPEN = 0.22f

/** How closed the eyes are [t] seconds into a blink, from 0 to 1. */
internal fun faceBlink(t: Float): Float = when {
    t < 0f -> 0f
    t < BLINK_CLOSE -> (t / BLINK_CLOSE).pow(2)
    t < BLINK_CLOSE + BLINK_HOLD -> 1f
    t < BLINK_CLOSE + BLINK_HOLD + BLINK_OPEN -> (1f - (t - BLINK_CLOSE - BLINK_HOLD) / BLINK_OPEN).pow(3)
    else -> 0f
}

/** A point of an eye, which flies to its sign: where in the eye (-0.5 to 0.5), its delay and its swerve. */
private class Flyer(val u: Float, val v: Float, val delay: Float, val swerve: Float)

/**
 * The living face: a pose that follows its target on springs, and the little lives on top of it (glances, blinks,
 * breath, the gestures of each look). [advance] moves it on; [dots] and [glows] say what to light. The same [seed]
 * plays the same face, so that tests and captures stay the same; without [blinks], it never blinks (a still face).
 */
@Suppress("TooManyFunctions", "LargeClass")
internal class FaceMotion(
    look: FaceLook,
    private val colors: FaceColors,
    seed: Int = 7,
    private val blinks: Boolean = true,
    private val expressive: Boolean = blinks
) {
    private val random = Random(seed)
    private val value = REST.copyOf().also { it.setColor(colorOf(look)) }
    private val speed = FloatArray(P.SIZE)
    private val flyers = flyers(random)
    private val orbRandom = Random(seed + 1)
    private val orbDots = orbDots(orbRandom)
    private val drift = FloatArray(DRIFT_WAVES) { orbRandom.nextFloat() * 2f * PI.toFloat() }
    private var spin = 0f
    private var sparkle = -1
    private var sparkleAt = -9f
    private var nextSparkle = 3f

    /** How far the face has curled into its resting sphere, from 0 (a face) to 1 (the sphere). */
    var orb = 0f
        private set
    private var dim = if (look == FaceLook.Asleep) ASLEEP_DIM else 1f

    var look: FaceLook = look
        private set

    /** Seconds into the current look. */
    var since = 0f
        private set

    /** What a busy face is doing now. */
    var work = FaceWork.Code
        private set

    /** How many sessions wait: from 2, the right eye of a waiting face shows the number. */
    var waiting = 0

    /** The looks of all open sessions: from two, one witness each under the eyes. */
    var sessions: List<FaceLook> = emptyList()

    /** Real activity pushed by the PC for a busy face; null keeps the automatic cycle. */
    var forcedWork: FaceWork? = null

    /** Active subagents orbiting above a busy face (drawn up to [MAX_SATELLITES]). */
    var subagents: Int = 0

    /** Index of the session shown by the face among [sessions], or -1 for no underline marker. */
    var lead: Int = -1

    /** Softly dims the face and matrix at night. */
    var nightDim: Boolean = false

    /** Emotional tone of a finished session, used when expressive. */
    var doneFeel: FaceDoneFeel = FaceDoneFeel.Sprint

    /** Explicit variant override (A, B, or C) for the settings preview; null uses automatic behavior. */
    var forcedVariant: FaceVariant? = null

    private val director = FaceAutoDirector()
    private val eyeOffX = FloatArray(2)
    private val eyeOffY = FloatArray(2)
    private var scene: ActiveScene? = null
    private var firefly: FireflyPos? = null
    private var breathRing: BreathRing? = null
    private var blinkAtL = -1f
    private var blinkAtR = -1f

    /** Currently active animation variant for the current [look]. */
    val activeVariant: FaceVariant
        get() = director.resolveVariant(look, since, doneFeel, forcedVariant, expressive)

    /** Currently running spontaneous micro-scene, if any. */
    val activeScene: FaceScene?
        get() = scene?.scene

    private var clock = 0f
    private var workSince = 0f
    private var workFor = WORK_MIN
    private var blinkAt = -1f
    private var nextBlink = 2f
    private var doubled = false
    private var glanceX = 0f
    private var glanceY = 0f
    private var nextGlance = 1f
    private val morph = FloatArray(2)
    private val shown = arrayOfNulls<FaceSign>(2)
    private var ring = RING_SECONDS
    private var signing = false

    /** How low the lids are, how high the eyes, how far they rise: for the tests. */
    val lid: Float get() = value[P.LID]
    val height: Float get() = value[P.HEIGHT]
    val lift: Float get() = value[P.LIFT]

    /** Turns to [next]: the springs carry the eyes from where they are. */
    fun show(next: FaceLook, forceReplay: Boolean = false) {
        if (next == look && !forceReplay) return
        val wasOrb = orb > 0.35f
        look = next
        since = 0f
        eyeOffX.fill(0f)
        eyeOffY.fill(0f)
        director.onShow(next, forcedVariant)
        resetForLook(next)
        if (expressive) triggerEntryScene(wasOrb, next)
    }

    private fun resetForLook(next: FaceLook) {
        if (next == FaceLook.Asleep && (!expressive || activeVariant != FaceVariant.Third)) orb = min(orb, 0f)
        if (next == FaceLook.Waiting || next == FaceLook.Done || next == FaceLook.Failed) ring = 0f
        if (next == FaceLook.Busy) {
            work = forcedWork ?: FaceWork.Code
            workSince = 0f
            workFor = WORK_MIN + random.nextFloat() * WORK_MIN
            if (expressive && activeVariant == FaceVariant.Second) ring = 0f
        }
        val keepFirefly = next == FaceLook.Busy && scene?.scene == FaceScene.Firefly
        if (scene != null && !keepFirefly) clearScene()
    }

    /** Plays a short micro-scene immediately when expressive. */
    fun triggerScene(next: FaceScene) {
        if (!expressive) return
        val active = ActiveScene(next, 0f, sceneDuration(next))
        scene = active
        firefly = computeFirefly(active)
        breathRing = computeBreathRing(active)
        if (next == FaceScene.Yawn) ring = RING_SECONDS
        if (next == FaceScene.Wink) blinkAtR = clock
    }

    private fun triggerEntryScene(wasOrb: Boolean, next: FaceLook) {
        val variant = activeVariant
        when {
            wasOrb && (next == FaceLook.Busy || next == FaceLook.Waiting) -> triggerScene(FaceScene.WakeUp)
            next == FaceLook.Sleepy && variant == FaceVariant.First -> triggerScene(FaceScene.Yawn)
            next == FaceLook.Done && variant == FaceVariant.First -> triggerScene(FaceScene.Wink)
            else -> Unit
        }
    }

    private fun clearScene() {
        scene = null
        firefly = null
        breathRing = null
    }

    /** Moves the face on by [seconds] of real time; a long pause counts as a quarter of a second. */
    fun advance(seconds: Float) {
        var left = seconds.coerceIn(0f, MAX_FRAME) * SPEED
        while (left > 0f) {
            val dt = min(STEP, left)
            step(dt)
            left -= dt
        }
    }

    /** How far each eye has turned into its sign, from 0 (an eye) to 1 (the sign). */
    fun morph(eye: Int): Float = morph[eye]

    /** The sign an eye turns into, or turned into last. */
    fun sign(eye: Int): FaceSign? = shown[eye]

    /** How closed one eye ([side]: -1 left, 1 right) is now: winks stay on the right eye. */
    fun shutEye(side: Int): Float {
        val variant = activeVariant
        return when {
            look == FaceLook.Asleep -> 0f
            look == FaceLook.Done && !(expressive && variant == FaceVariant.First && side > 0) -> 0f
            else -> openShutEye(side, variant)
        }
    }

    private fun openShutEye(side: Int, variant: FaceVariant): Float {
        val slow = if (look == FaceLook.Sleepy) 0.5f else 1f
        var shut = faceBlink((clock - blinkAt) * slow)
        val hopWink = expressive && look == FaceLook.Waiting && variant == FaceVariant.Second
        if (hopWink && side > 0) {
            val cy = since % SIGN_CYCLE
            if (cy > 5.5f && cy < 6.25f) {
                val p = (cy - 5.5f) / 0.75f
                val wink = when {
                    p < 0.16f -> (p / 0.16f).pow(2)
                    p < 0.60f -> 1f
                    else -> (1f - (p - 0.60f) / 0.40f).pow(2)
                }
                shut = max(shut, wink * 0.94f)
            }
        }
        if (expressive) {
            val sideBlink = if (side < 0) blinkAtL else blinkAtR
            shut = max(shut, faceBlink((clock - sideBlink) * 1.15f))
            scene?.let { shut = max(shut, sceneShutEye(it, side)) }
        }
        return shut
    }

    /** How closed the eyes are now: never while smiling in Sprint/Relief, twice as slow when sleepy. */
    fun shut(): Float = max(shutEye(-1), shutEye(1))

    private fun step(dt: Float) {
        clock += dt
        since += dt
        updateScene(dt)
        if (expressive) updateDynamicEyeOffsets(extrasContext(), eyeOffX, eyeOffY)
        val target = target()
        for (i in 0 until P.SIZE) {
            val color = i >= P.RED
            val stiffness = if (color) COLOR_STIFFNESS else STIFFNESS
            val damping = if (color) COLOR_DAMPING else DAMPING
            speed[i] += ((target[i] - value[i]) * stiffness - speed[i] * damping) * dt
            value[i] += speed[i] * dt
        }
        rest(dt)
        blinkAndGlance(dt)
        turnWork()
        val sign = signTime()
        if (sign && !signing) ring = 0f
        signing = sign
        ring += dt
        for (eye in 0..1) {
            val wanted = if (sign) signOf(eye) else null
            if (wanted != null) shown[eye] = wanted
            morph[eye] = (morph[eye] + if (wanted != null) dt / MORPH_IN else -dt / MORPH_OUT).coerceIn(0f, 1f)
        }
    }

    private fun updateScene(dt: Float) {
        if (!expressive) {
            if (scene != null) clearScene()
            return
        }
        val active = scene
        if (active != null) {
            active.time += dt
            firefly = computeFirefly(active)
            breathRing = computeBreathRing(active)
            if (active.time >= active.duration) clearScene()
            return
        }
        director.tick(
            dt,
            DirectorTick(look, since, activeVariant, forcedVariant, hasScene = false),
            random,
            ::triggerScene
        ) { ring = 0f }
    }

    /** Asleep: the dodo curls into the sphere after a while, dims, and the sphere turns, wanders and glints. */
    private fun rest(dt: Float) {
        val dodoLimit = if (expressive && activeVariant == FaceVariant.Third) AURORA_DODO_SECONDS else DODO_SECONDS
        val curling = look == FaceLook.Asleep && since > dodoLimit
        orb = (orb + if (curling) dt / ORB_CURL else -dt / ORB_WAKE).coerceIn(0f, 1f)
        val asleepDim = ASLEEP_DIM + (ORB_DIM - ASLEEP_DIM) * orb
        val targetDim = (if (look == FaceLook.Asleep) asleepDim else 1f) * (if (nightDim) NIGHT_DIM else 1f)
        dim += (targetDim - dim) * min(1f, dt * DIM_RATE)
        spin += dt * ORB_SPIN * (1f + SPIN_SWAY * wave(0))
        nextSparkle -= dt
        if (orb > 0f && nextSparkle < 0f) {
            sparkle = orbRandom.nextInt(orbDots.size)
            sparkleAt = clock
            nextSparkle = SPARKLE_MIN + orbRandom.nextFloat() * SPARKLE_SPREAD
        }
    }

    /** A blink every few seconds, sometimes twice; a glance now and then, often with a blink when it goes far. */
    private fun blinkAndGlance(dt: Float) {
        val canBlink = blinks && look != FaceLook.Done && look != FaceLook.Asleep
        nextBlink -= dt
        if (canBlink && nextBlink < 0f) {
            blinkAt = clock
            doubled = !doubled && random.nextFloat() < DOUBLE_BLINK
            nextBlink = if (doubled) DOUBLE_GAP else BLINK_MIN + random.nextFloat() * BLINK_SPREAD
        }
        nextGlance -= dt
        if (nextGlance < 0f) {
            val x = (random.nextFloat() - 0.5f) * 0.16f * BIGGER
            val y = (random.nextFloat() - 0.5f) * 0.06f * BIGGER
            val far = hypot(x - glanceX, y - glanceY) > FAR_GLANCE && clock - blinkAt > BLINK_REST
            glanceX = x
            glanceY = y
            nextGlance = GLANCE_MIN + random.nextFloat() * GLANCE_SPREAD
            if (canBlink && far && random.nextFloat() < GLANCE_BLINK) {
                blinkAt = clock
                nextBlink = max(nextBlink, BLINK_REST * 3)
            }
        }
    }

    /** A busy face follows [forcedWork] when given, or cycles reading/thinking/typing every 15 to 30 seconds. */
    private fun turnWork() {
        if (look != FaceLook.Busy) return
        val forced = forcedWork
        if (forced != null) {
            if (forced != work) {
                work = forced
                workSince = since
                if (blinks && clock - blinkAt > BLINK_REST) blinkAt = clock
            }
        } else if (since - workSince > workFor) {
            work = FaceWork.entries[(work.ordinal + 1) % FaceWork.entries.size]
            workSince = since
            workFor = WORK_MIN + random.nextFloat() * WORK_MIN
            if (blinks && clock - blinkAt > BLINK_REST) blinkAt = clock
        }
    }

    private fun signOf(eye: Int): FaceSign? = when {
        eye == 0 -> look.leftSign
        look == FaceLook.Waiting -> FaceSign.count(waiting)
        else -> look.rightSign
    }

    private fun signTime(): Boolean {
        val cycle = since % SIGN_CYCLE
        val variant = activeVariant
        val blocked = expressive && (
            (look == FaceLook.Done && variant == FaceVariant.Third && since < 0.85f) ||
                (look == FaceLook.Failed && variant == FaceVariant.Second && cycle < 2.2f) ||
                (look == FaceLook.Failed && variant == FaceVariant.Third && cycle < 0.85f) ||
                scene?.scene == FaceScene.Impatient
            )
        return look.leftSign != null && !blocked && cycle > SIGN_FROM && cycle < SIGN_UNTIL
    }

    /** Where the pose wants to be now: the look's pose and gestures, the breath, the pinch before a sign. */
    private fun target(): FloatArray {
        val p = REST.copyOf()
        val variant = activeVariant
        p.setColor(colorOf(look))
        p.applyPoseForLook(variant)
        val breath = sin(since * 2f * PI.toFloat() / BREATH_SECONDS)
        p[P.HEIGHT] *= 1f + 0.025f * breath
        p[P.Y] += 0.005f * breath
        val cycle = since % SIGN_CYCLE
        val dizzy = look == FaceLook.Failed && variant == FaceVariant.Second
        val skipPinch = expressive && (scene != null || dizzy)
        val inPinch = cycle > PINCH_FROM && cycle < SIGN_FROM
        if (look.leftSign != null && !skipPinch && inPinch) {
            p[P.HEIGHT] *= 0.8f
            p[P.WIDTH] *= 1.09f
        }
        if (expressive) scene?.let { p.applyScenePose(it, firefly) }
        return p
    }

    private fun FloatArray.applyPoseForLook(variant: FaceVariant) {
        when (look) {
            FaceLook.Busy -> applyBusyPose(
                BusyPoseInput(variant, work, since, since - workSince, glanceX, expressive)
            )

            FaceLook.Waiting -> applyWaitingPose(variant, since, glanceX, glanceY, expressive)

            FaceLook.Done -> applyDonePose(variant, since, expressive)

            FaceLook.Failed -> applyFailedPose(variant, since, expressive)

            FaceLook.Sleepy -> applySleepyPose(variant, since, glanceX, glanceY, expressive)

            FaceLook.Asleep -> applyAsleepPose(variant, since, expressive)
        }
    }

    private fun colorOf(look: FaceLook) = when (look) {
        FaceLook.Done -> colors.done
        FaceLook.Failed -> colors.failed
        else -> colors.accent
    }

    /** The colour of the eyes now, which glides from one look's to the next. */
    fun color(alpha: Float = 1f) = Color(
        value[P.RED].coerceIn(0f, 1f),
        value[P.GREEN].coerceIn(0f, 1f),
        value[P.BLUE].coerceIn(0f, 1f),
        alpha.coerceIn(0f, 1f)
    )

    /** The size of an eye, squashed by a blink, stretched when it rises fast and squashed when it lands. */
    private fun eyeSize(side: Int): Pair<Float, Float> {
        val stretch = (-speed[P.LIFT] * 0.45f).coerceIn(-0.15f, 0.22f)
        val asymmetry = if (side > 0) 1f - value[P.ASYMMETRY] else 1f + value[P.ASYMMETRY] * 0.2f
        val loonaSize = if (expressive) {
            if (side > 0) 1f - value[P.ASYM_SIZE] * 0.5f else 1f + value[P.ASYM_SIZE] * 0.5f
        } else {
            1f
        }
        val height = max(0.05f, value[P.HEIGHT] * (1f - shutEye(side) * 0.92f) * asymmetry * loonaSize) *
            (1f + stretch)
        val width = value[P.WIDTH] * loonaSize * (1f + (value[P.HEIGHT] - height) * 0.16f) * (1f - stretch * 0.5f)
        return width to height
    }

    /** The lit dots: the two eyes (or their signs, or their dots in flight), then the extras and the witnesses. */
    fun dots(): List<FaceDot> {
        val lit = buildList {
            val tilt = value[P.TILT] * (1f - max(morph[0], morph[1]))
            val eyes = buildList {
                for (eye in 0..1) {
                    val side = if (eye == 0) -1 else 1
                    if (morph[eye] <= 0f) eyeDots(eye, side, tilt) else flight(eye, side)
                }
            }
            if (orb > 0f) sphere(eyes) else addAll(eyes)
            extras()
            pips()
        }
        return if (dim >= 1f) lit else lit.map { it.copy(color = it.color.copy(alpha = it.color.alpha * dim)) }
    }

    /**
     * The resting sphere: dots on a ball that turns slowly and breathes, bright in front and faint behind. Asleep, it
     * gathers from the shut eyes ([eyes]); woken, it bursts into a cloud and its dots fly on to the opening eyes.
     */
    private fun MutableList<FaceDot>.sphere(eyes: List<FaceDot>) {
        if (eyes.isEmpty()) return
        val turn = spin
        val lean = ORB_LEAN + LEAN_SWAY * wave(1)
        val radius = ORB_RADIUS * (1f + 0.035f * sin(clock * 2f * PI.toFloat() / BREATH_SECONDS) + PULSE_SWAY * wave(2))
        val (cx, cy) = orbCenter()
        val flash = max(0f, 1f - (clock - sparkleAt) / SPARKLE_SECONDS)
        val color = color()
        val asleep = look == FaceLook.Asleep
        val isAurora = expressive && asleep && activeVariant == FaceVariant.Third
        orbDots.forEachIndexed { n, d ->
            val x1 = d.x * cos(turn) + d.z * sin(turn)
            val z1 = -d.x * sin(turn) + d.z * cos(turn)
            val y = d.y * cos(lean) - z1 * sin(lean)
            val z = d.y * sin(lean) + z1 * cos(lean)
            val near = (z + 1f) / 2f
            val glint = if (n == sparkle) flash else 0f
            val baseLit = max(ORB_FAINT + (1f - ORB_FAINT) * near.pow(1.6f), glint)
            val (lit, dotColor) = if (isAurora) auroraDot(x1, clock, baseLit, color, colors.done) else baseLit to color
            val shade = (min(RELIEF_STEPS - 1, (lit * RELIEF_STEPS).toInt()) + 0.5f) / RELIEF_STEPS
            val sx = cx + x1 * radius
            val sy = cy + y * radius
            val sr = FACE_PITCH * (0.16f + 0.26f * near + SPARKLE_GROW * glint)
            val eye = eyes[n * eyes.size / orbDots.size]
            if (asleep) {
                // Curling: from its place on the shut eyes, along an arc, to its place on the ball.
                val e = faceEase(((orb - d.delay * ORB_LATE) / (1f - ORB_LATE)).coerceIn(0f, 1f))
                val bow = sin(e * PI.toFloat()) * ORB_BOW
                add(
                    FaceDot(
                        eye.x + (sx - eye.x) * e + bow * d.swerve,
                        eye.y + (sy - eye.y) * e - bow,
                        eye.radius + (sr - eye.radius) * e,
                        dotColor.copy(alpha = eye.color.alpha + (shade - eye.color.alpha) * e)
                    )
                )
            } else {
                // Waking: the ball bursts, then each dot flies to the eyes, one after the other.
                val a = 1f - orb
                val burst = if (a < BURST_END) sin(a / BURST_END * PI.toFloat()) else 0f
                val bx = sx + (x1 + d.jx) * BURST_X * burst
                val by = sy + (y + d.jy) * BURST_Y * burst
                val e = faceEase(((a - FLY_FROM - d.delay * ORB_LATE) / FLY_SPAN).coerceIn(0f, 1f))
                add(
                    FaceDot(
                        bx + (eye.x - bx) * e,
                        by + (eye.y - by) * e - sin(e * PI.toFloat()) * ORB_BOW * (0.4f + d.delay),
                        sr + (eye.radius - sr) * e,
                        eye.color.copy(alpha = shade + (eye.color.alpha - shade) * e)
                    )
                )
            }
        }
    }

    private fun MutableList<FaceDot>.eyeDots(eye: Int, side: Int, tilt: Float) {
        val (w, h) = eyeSize(side)
        val cosT = cos(tilt)
        val sinT = sin(tilt)
        val conv = if (expressive) value[P.CONVERGE] else 0f
        val ox = side * (EYE_OFFSET - conv) + value[P.X] + eyeOffX[eye]
        val oy = value[P.Y] + eyeOffY[eye]
        val reach = ceil((max(w, h) * 0.62f + 0.03f) / FACE_PITCH).toInt()
        val gridX = ((ox * cosT - oy * sinT) / FACE_PITCH).roundToInt()
        val gridY = ((value[P.LIFT] + ox * sinT + oy * cosT) / FACE_PITCH).roundToInt()
        val color = color()
        val light = light()
        val round = look != FaceLook.Asleep
        for (j in gridY - reach..gridY + reach) {
            for (i in gridX - reach..gridX + reach) {
                val dotX = i * FACE_PITCH
                val dotY = j * FACE_PITCH
                val b = dotY - value[P.LIFT]
                val x = dotX * cosT + b * sinT - ox
                val y = b * cosT - dotX * sinT - oy
                val fill = fill(x, y, w, h, side)
                if (fill >
                    0.04f
                ) {
                    add(
                        litDot(
                            dotX,
                            dotY,
                            fill,
                            if (round) faceShade(x / (w / 2), y / (h / 2), light) else null,
                            color
                        )
                    )
                }
            }
        }
    }

    /** A dot of an eye: flat when [shade] is null (shut eyes), else in relief, its size and light from the shade. */
    private fun litDot(x: Float, y: Float, fill: Float, shade: Float?, color: Color): FaceDot = if (shade == null) {
        FaceDot(x, y, FACE_PITCH * (0.14f + 0.32f * fill), color)
    } else {
        FaceDot(
            x,
            y,
            FACE_PITCH * (RELIEF_SMALL + RELIEF_GROW * min(1f, fill * shade * RELIEF_BOOST)),
            color.copy(alpha = RELIEF_FLOOR + (1f - RELIEF_FLOOR) * shade)
        )
    }

    /** Where the light on the eyes comes from: mostly from the front, leaning towards where they look. */
    private fun light(): Triple<Float, Float, Float> {
        val x = value[P.X] * LIGHT_FOLLOWS_X + LIGHT_X
        val y = value[P.Y] * LIGHT_FOLLOWS_Y + LIGHT_Y
        val n = sqrt(x * x + y * y + 1f)
        return Triple(x / n, y / n, 1f / n)
    }

    /** How lit a dot at ([x], [y]) from the middle of an eye is: a rounded square cut by the lid or the cheek. */
    private fun fill(x: Float, y: Float, w: Float, h: Float, side: Int): Float {
        val corner = min(w, h) * 0.42f
        val qx = abs(x) - w / 2 + corner
        val qy = abs(y) - h / 2 + corner
        var d = hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - corner
        val lidDelta = if (expressive) {
            if (side > 0) value[P.ASYM_LID] else -value[P.ASYM_LID] * 0.6f
        } else {
            0f
        }
        val lid = max(0f, value[P.LID] + lidDelta)
        val slant = value[P.SLANT]
        if (lid > 0.02f || abs(slant) > 0.02f) d = max(d, -h / 2 + h * lid - slant * h * 0.88f * side * x / w - y)
        val cheek = (value[P.CHEEK] + if (expressive && side > 0) value[P.ASYM_CHEEK] else 0f).coerceIn(0f, 1f)
        if (cheek > 0.02f) {
            val cheekY = h / 2 + h * 0.62f - h * cheek * 1.02f
            d = max(d, (1f - hypot(x / (w * 0.74f), (y - cheekY) / (h * 0.62f))) * h * 0.5f)
        }
        return min(1f, 0.5f - d / 0.04f)
    }

    /** The dots of an eye fly to its sign one by one, along an arc, and grow as they land. */
    private fun MutableList<FaceDot>.flight(eye: Int, side: Int) {
        val sign = shown[eye] ?: return
        val (w, h) = eyeSize(side)
        val m = morph[eye]
        val x0 = side * EYE_OFFSET + value[P.X] * (1f - m)
        val y0 = value[P.LIFT] + value[P.Y] * (1f - m)
        val top = value[P.LID]
        val glyph = sign.dots
        val color = color()
        flyers.forEachIndexed { n, f ->
            val e = faceEase((m * 1.55f - f.delay * 0.55f).coerceIn(0f, 1f))
            val ux = f.u * w
            val ex = snap(x0 + ux) - x0
            var ey = -h / 2 + h * (top + (f.v + 0.5f) * (1f - top))
            if (value[P.CHEEK] > 0.02f) ey = -h / 2 + (ey + h / 2) * (1f - value[P.CHEEK] * 0.55f) + ux * ux * 0.8f
            ey = snap(y0 + ey) - y0
            val (gx, gy) = glyph[n * glyph.size / flyers.size]
            val bow = sin(e * PI.toFloat()) * 0.2f
            val x = ex + (gx - ex) * e + bow * f.swerve
            val y = ey + (gy - ey) * e - bow * (0.4f + f.delay * 0.5f)
            add(FaceDot(x0 + x, y0 + y, FACE_PITCH * (0.42f + 0.03f * min(1f, e * 1.6f)), color))
        }
    }

    private fun extrasContext(): ExtrasContext = ExtrasContext(
        look = look,
        variant = activeVariant,
        since = since,
        orb = orb,
        x = value[P.X],
        y = value[P.Y],
        lift = value[P.LIFT],
        tilt = value[P.TILT],
        blush = value[P.BLUSH],
        color = color(),
        colors = colors,
        firefly = firefly
    )

    /** Three dots that pulse over a thinking face; orbiting satellites for subagents; confetti when happy. */
    private fun MutableList<FaceDot>.extras() {
        val variant = activeVariant
        val showThinkDots = !expressive || variant == FaceVariant.First
        if (look == FaceLook.Busy && work == FaceWork.Think && showThinkDots) thinkingDots()
        if (look == FaceLook.Busy && subagents > 0) satellites()
        if (expressive) addLoonaExtras(extrasContext())
        if (look == FaceLook.Asleep && orb < 1f) asleepExtras(variant)
        if (look == FaceLook.Done && (!expressive || variant == FaceVariant.Second)) confetti()
    }

    private fun MutableList<FaceDot>.thinkingDots() {
        for (i in 0..2) {
            val alpha = 0.3f + 0.7f * max(0f, sin(since * 5f - i * 0.9f))
            disc((57 + i * 7) * FACE_PITCH, -25 * FACE_PITCH, 3, color(alpha))
        }
    }

    private fun MutableList<FaceDot>.asleepExtras(variant: FaceVariant) {
        if (expressive && variant == FaceVariant.Second) {
            addDreamStars(since, orb, color(), colors.gold)
        } else {
            sleepingZs()
        }
    }

    private fun MutableList<FaceDot>.confetti() {
        val crouch = if (expressive) SPRINT_CROUCH else CROUCH
        val c = since - crouch
        if (c <= 0f || c >= CONFETTI_SECONDS) return
        val tints = listOf(colors.accent, colors.done, colors.failed, colors.waiting)
        for (i in 0 until CONFETTI) {
            val angle = i * 2.4f
            val reach = c * (0.5f + i % 5 * 0.14f)
            val x = cos(angle) * reach * 1.1f
            val y = -0.1f + sin(angle) * reach * 0.6f + c * c * 0.1f
            disc(x, y, 2, tints[i % tints.size].copy(alpha = 1f - c / CONFETTI_SECONDS))
        }
    }

    /** Up to [MAX_SATELLITES] discrete dots orbiting softly above the eyes when subagents work in parallel. */
    private fun MutableList<FaceDot>.satellites() {
        val count = min(subagents, MAX_SATELLITES)
        for (i in 0 until count) {
            val angle = clock * SATELLITE_SPEED + i * 2f * PI.toFloat() / count
            val depth = (sin(angle) + 1f) / 2f
            val x = cos(angle) * SATELLITE_RX
            val y = SATELLITE_Y + sin(angle) * SATELLITE_RY
            disc(x, y, 1, color(SATELLITE_DIM + SATELLITE_LIT * depth))
        }
    }

    /** Three Zs that rise to the upper right and fade, one after the other. */
    private fun MutableList<FaceDot>.sleepingZs() {
        for (i in 0..2) {
            val c = ((since * 0.25f + i / 3f) % 1f + 1f) % 1f
            val x = ((0.6f + c * 0.34f) / FACE_PITCH).roundToInt()
            val y = ((-0.02f - c * 0.36f) / FACE_PITCH).roundToInt()
            val tint = color(sin(c * PI.toFloat()) * (1f - orb))
            Z.forEachIndexed { j, row ->
                row.forEachIndexed { k, lit ->
                    if (lit ==
                        '#'
                    ) {
                        disc((x + k) * FACE_PITCH, (y + j) * FACE_PITCH, 1, tint)
                    }
                }
            }
        }
    }

    /** One witness per session from two on, in a row under the eyes; none asleep. */
    private fun MutableList<FaceDot>.pips() {
        if (sessions.size < 2 || look == FaceLook.Asleep) return
        sessions.forEachIndexed { n, session ->
            val x = ((n - (sessions.size - 1) / 2f) * PIP_GAP).roundToInt()
            when (session) {
                FaceLook.Busy -> AROUND.forEachIndexed { k, (i, j) ->
                    val turn = ((clock * 1.4f + n * 0.3f - k / 8f) % 1f + 1f) % 1f
                    val alpha = 0.2f + 0.75f * (1f - turn).pow(3)
                    disc((x + i) * FACE_PITCH, (PIPS_ROW + j) * FACE_PITCH, 1, colors.accent.copy(alpha = alpha))
                }

                FaceLook.Sleepy -> {
                    val alpha = SLEEPY_PIP_MIN + SLEEPY_PIP_SWAY * (0.5f + 0.5f * sin(clock * 1.2f))
                    for (i in -1..1) {
                        disc((x + i) * FACE_PITCH, PIPS_ROW * FACE_PITCH, 1, colors.accent.copy(alpha = alpha))
                    }
                }

                FaceLook.Waiting -> {
                    val alpha = 0.55f + 0.45f * sin(clock * 6.5f)
                    disc(x * FACE_PITCH, PIPS_ROW * FACE_PITCH, 3, colors.waiting.copy(alpha = alpha))
                }

                FaceLook.Done -> disc(x * FACE_PITCH, PIPS_ROW * FACE_PITCH, 2, colors.done)

                FaceLook.Failed -> CROSS.forEach { (i, j) ->
                    disc((x + i) * FACE_PITCH, (PIPS_ROW + j) * FACE_PITCH, 1, colors.failed)
                }

                FaceLook.Asleep -> Unit
            }
            if (n == lead) {
                for (i in -1..1) {
                    disc((x + i) * FACE_PITCH, (PIPS_ROW + LEAD_ROW_OFFSET) * FACE_PITCH, 1, color(LEAD_ALPHA))
                }
            }
        }
    }

    /** A round patch of matrix dots of [size] dots around ([x], [y]). */
    private fun MutableList<FaceDot>.disc(x: Float, y: Float, size: Int, color: Color) {
        val cx = (x / FACE_PITCH).roundToInt()
        val cy = (y / FACE_PITCH).roundToInt()
        for (j in 1 - size until size) {
            for (i in 1 - size until size) {
                if (i * i + j * j < size * size - size + 0.5f) {
                    add(FaceDot((cx + i) * FACE_PITCH, (cy + j) * FACE_PITCH, FACE_PITCH * 0.45f, color))
                }
            }
        }
    }

    /** The light behind the eyes, and the wave that runs out when a sign comes. */
    fun glows(): List<FaceGlow> = buildList {
        val dim = if (look == FaceLook.Asleep) ASLEEP_GLOW else 1f
        val eyes = 1f - orb
        if (eyes > 0f) {
            for (side in listOf(-1, 1)) {
                add(FaceGlow(side * 0.44f + value[P.X], value[P.LIFT] + value[P.Y], 0.5f, 0f, 0.45f * dim * eyes))
            }
        }
        if (orb > 0f) {
            val (cx, cy) = orbCenter()
            add(FaceGlow(cx, cy, ORB_RADIUS * 1.6f, 0f, 0.45f * dim * orb))
        }
        if (ring < RING_SECONDS) {
            val r = 0.15f + ring * 1.1f
            add(FaceGlow(0f, value[P.LIFT], r + 0.05f, max(0f, r - 0.14f), 0.9f * (1f - ring / RING_SECONDS)))
        }
        if (expressive) {
            breathRing?.let {
                add(FaceGlow(0f, value[P.LIFT] + 0.05f, it.radius, max(0f, it.radius - 0.12f), it.alpha))
            }
            firefly?.let { add(FaceGlow(it.x, it.y, 0.18f, 0f, 0.35f * it.alpha)) }
        }
    }

    /** A slow wandering value from -1 to 1: two waves of unrelated speeds, each shifted by the face's own luck. */
    private fun wave(k: Int): Float =
        (sin(clock * DRIFT_SPEEDS[k * 2] + drift[k * 2]) + sin(clock * DRIFT_SPEEDS[k * 2 + 1] + drift[k * 2 + 1])) / 2f

    /** Where the sphere floats: it wanders slowly across the face, so that no part of the screen stays lit. */
    private fun orbCenter(): Pair<Float, Float> = DRIFT_X * wave(3) to ORB_Y + DRIFT_Y * wave(4)

    private companion object {
        const val MAX_FRAME = 0.25f
        const val RING_SECONDS = 1.3f
        const val BREATH_SECONDS = 4.2f
        const val WORK_MIN = 15f
        const val BLINK_MIN = 2.4f
        const val BLINK_SPREAD = 3.6f
        const val BLINK_REST = 0.5f
        const val DOUBLE_BLINK = 0.2f
        const val DOUBLE_GAP = 0.38f
        const val GLANCE_MIN = 0.9f
        const val GLANCE_SPREAD = 2.2f
        const val GLANCE_BLINK = 0.6f
        const val FAR_GLANCE = 0.08f
        const val CONFETTI = 26
        const val CONFETTI_SECONDS = 2f
        const val PIP_GAP = 9f
        const val LEAD_ROW_OFFSET = 4
        const val LEAD_ALPHA = 0.75f
        const val SLEEPY_PIP_MIN = 0.30f
        const val SLEEPY_PIP_SWAY = 0.18f
        const val MAX_SATELLITES = 3
        const val SATELLITE_SPEED = 1.15f
        const val SATELLITE_RX = 0.56f
        const val SATELLITE_RY = 0.05f
        const val SATELLITE_Y = -0.36f
        const val SATELLITE_DIM = 0.35f
        const val SATELLITE_LIT = 0.60f
        val AROUND = listOf(-1 to -1, 0 to -1, 1 to -1, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0)
        val CROSS = listOf(-1 to -1, 1 to -1, 0 to 0, -1 to 1, 1 to 1)

        /** Points spread evenly over a ball (a Fibonacci sphere), each with its own delay, swerve and burst. */
        fun orbDots(random: Random): List<OrbDot> = List(ORB_DOTS) { i ->
            val y = 1f - 2f * (i + 0.5f) / ORB_DOTS
            val r = sqrt(1f - y * y)
            val a = i * GOLDEN_ANGLE
            OrbDot(
                cos(a) * r,
                y,
                sin(a) * r,
                random.nextFloat() - 0.5f,
                random.nextFloat() - 0.5f,
                random.nextFloat(),
                (random.nextFloat() - 0.5f) * 0.3f
            )
        }

        fun FloatArray.setColor(color: Color) {
            this[P.RED] = color.red
            this[P.GREEN] = color.green
            this[P.BLUE] = color.blue
        }

        /** The points of an eye, in a rounded grid of 26 × 36, each with its own delay and swerve. */
        fun flyers(random: Random): List<Flyer> = buildList {
            for (j in 0 until 36) {
                for (i in 0 until 26) {
                    val u = (i + 0.5f) / 26 - 0.5f
                    val v = (j + 0.5f) / 36 - 0.5f
                    val a = max(0f, abs(u) - 0.1f) / 0.4f
                    val b = max(0f, abs(v) - 0.2f) / 0.3f
                    if (a * a + b * b < 1.02f) add(Flyer(u, v, random.nextFloat(), random.nextFloat() - 0.5f))
                }
            }
        }
    }
}

/*
 * The relief of the eyes, as a dot sphere on a wall panel taught us: each eye is a little lit bead, whose dots
 * shine where it faces the light and fade on its edges. The light leans with the look, so the shine shows where the
 * eyes go before they get there. Shades come in a few steps only, so that each frame draws a handful of paths.
 */
private const val RELIEF_STEPS = 5
private const val RELIEF_AMBIENT = 0.24f
private const val RELIEF_DIFFUSE = 0.66f
private const val RELIEF_SHINE = 0.55f
private const val RELIEF_SHINE_POWER = 18
private const val RELIEF_BULGE = 0.92f
private const val RELIEF_FLOOR = 0.18f
private const val RELIEF_SMALL = 0.12f
private const val RELIEF_GROW = 0.36f
private const val RELIEF_BOOST = 1.15f
private const val LIGHT_X = -0.25f
private const val LIGHT_Y = -0.35f
private const val LIGHT_FOLLOWS_X = 2.6f
private const val LIGHT_FOLLOWS_Y = 3f

/**
 * How lit a dot of an eye is, from 0 to 1, in [RELIEF_STEPS] steps: ([u], [v]) is where it stands in the eye, from -1
 * to 1 edge to edge, and [light] the direction of the light, of length 1.
 */
internal fun faceShade(u: Float, v: Float, light: Triple<Float, Float, Float>): Float {
    val edge = min(1f, u * u + v * v)
    val nx = u * RELIEF_BULGE
    val ny = v * RELIEF_BULGE
    val nz = sqrt(1f - edge * RELIEF_BULGE)
    val diffuse = max(0f, nx * light.first + ny * light.second + nz * light.third)
    val lit = min(1f, RELIEF_AMBIENT + RELIEF_DIFFUSE * diffuse + RELIEF_SHINE * diffuse.pow(RELIEF_SHINE_POWER))
    return (min(RELIEF_STEPS - 1, (lit * RELIEF_STEPS).toInt()) + 0.5f) / RELIEF_STEPS
}

private fun snap(x: Float) = (x / FACE_PITCH).roundToInt() * FACE_PITCH

internal fun faceEase(x: Float) = if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f

/** A point of the resting sphere: where on the ball, how it bursts, its delay and its swerve. */
internal class OrbDot(
    val x: Float,
    val y: Float,
    val z: Float,
    val jx: Float,
    val jy: Float,
    val delay: Float,
    val swerve: Float
)

/** Seconds of « Il dort » before the shut eyes curl into the resting sphere. */
internal const val DODO_SECONDS = 6f

/** The sphere: how many dots, how big, where, how fast it turns and leans; how long it takes to curl and to wake. */
private const val ORB_DOTS = 460
private const val ORB_RADIUS = 0.36f
private const val ORB_Y = 0.04f
private const val ORB_SPIN = 0.35f
private const val ORB_LEAN = 0.35f
private const val ORB_FAINT = 0.08f
private const val ORB_CURL = 1.5f
private const val ORB_WAKE = 1.6f
private const val ORB_LATE = 0.25f
private const val ORB_BOW = 0.08f
private const val GOLDEN_ANGLE = 2.39996f

/** Waking: the burst takes the first 45 %, the flight to the eyes starts at 30 % and lasts 45 %. */
private const val BURST_END = 0.45f
private const val BURST_X = 0.55f
private const val BURST_Y = 0.4f
private const val FLY_FROM = 0.3f
private const val FLY_SPAN = 0.45f

/**
 * Chance in the sphere: it turns faster or slower, leans, swells a little and wanders across the face, each along
 * two slow waves of its own; now and then one of its dots glints.
 */
private const val DRIFT_WAVES = 10
private val DRIFT_SPEEDS = floatArrayOf(0.21f, 0.53f, 0.17f, 0.41f, 0.29f, 0.67f, 0.071f, 0.19f, 0.093f, 0.23f)
private const val SPIN_SWAY = 0.7f
private const val LEAN_SWAY = 0.3f
private const val PULSE_SWAY = 0.04f
private const val DRIFT_X = 0.45f
private const val DRIFT_Y = 0.08f
private const val SPARKLE_MIN = 1.5f
private const val SPARKLE_SPREAD = 4f
private const val SPARKLE_SECONDS = 0.6f
private const val SPARKLE_GROW = 0.15f

/**
 * The dodo lasts a few seconds only, so it stays fully lit. The sphere may stay half an hour: it is dimmed a little,
 * since even wandering it keeps lighting the same band of the OLED screen, and lights up again when it wakes.
 */
private const val ASLEEP_DIM = 1f
private const val ORB_DIM = 0.75f
private const val DIM_RATE = 3f

/** The light behind sleeping eyes, against the awake one: the matrix dims, which spares the screen. */
internal const val ASLEEP_GLOW = 0.35f

/** Soft brightness factor applied to the face and matrix at night. */
internal const val NIGHT_DIM = 0.55f

/** A Z of the sleeping face, 5 dots wide. */
private val Z = listOf("#####", "...#.", "..#..", ".#...", "#####")

/**
 * The dots of a face as it arrives ([arrival] from 0 to 1) or leaves (from 1 to 0): each one flies, along an arc and
 * after its own little delay, from a place of the matrix scattered around the face to its own, and grows as it
 * lands. At 1 the face is untouched. Each dot keeps the same starting place from one frame to the next.
 */
internal fun arriving(dots: List<FaceDot>, arrival: Float): List<FaceDot> {
    if (arrival >= 1f) return dots
    val light = min(1f, arrival * ARRIVAL_LIGHT)
    return dots.map { dot ->
        val i = (dot.x / FACE_PITCH).roundToInt()
        val j = (dot.y / FACE_PITCH).roundToInt()
        val delay = scatter(i, j, 0) * ARRIVAL_SPREAD
        val e = faceEase(((arrival - delay) / (1f - ARRIVAL_SPREAD)).coerceIn(0f, 1f))
        if (e >= 1f && light >= 1f) return@map dot
        val fromX = snap((scatter(i, j, 1) - 0.5f) * ARRIVAL_WIDTH)
        val fromY = snap((scatter(i, j, 2) - 0.5f) * ARRIVAL_HEIGHT)
        val bow = sin(e * PI.toFloat()) * ARRIVAL_BOW
        FaceDot(
            fromX + (dot.x - fromX) * e + bow * (scatter(i, j, 3) - 0.5f),
            fromY + (dot.y - fromY) * e - bow * 0.5f,
            FACE_PITCH * ARRIVAL_SEED + (dot.radius - FACE_PITCH * ARRIVAL_SEED) * e,
            dot.color.copy(alpha = dot.color.alpha * light)
        )
    }
}

/** A number from 0 to 1, always the same for a dot of the matrix ([i], [j]) and a [salt]. */
private fun scatter(i: Int, j: Int, salt: Int): Float {
    var h = i * 73_856_093 xor j * 19_349_663 xor salt * 83_492_791
    h = (h xor (h ushr 13)) * 1_274_126_177
    h = h xor (h ushr 16)
    return (h and 0xFFFF) / 65_535f
}

/** Up to half of the arrival is spent waiting, so the dots come one by one. */
private const val ARRIVAL_SPREAD = 0.5f

/** Where the dots come from: across the face and beyond, in face units. */
private const val ARRIVAL_WIDTH = 2.4f
private const val ARRIVAL_HEIGHT = 1.1f
private const val ARRIVAL_BOW = 0.2f

/** A dot not yet landed: a faint seed of the matrix. */
private const val ARRIVAL_SEED = 0.18f

/** The dots light up in the first third of the arrival, and go out in the last third of the leaving. */
private const val ARRIVAL_LIGHT = 3f
