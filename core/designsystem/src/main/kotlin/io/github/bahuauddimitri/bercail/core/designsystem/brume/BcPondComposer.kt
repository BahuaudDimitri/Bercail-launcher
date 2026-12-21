@file:Suppress("MagicNumber") // Deterministic 5-plane studio composition geometry and placement ranges.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal enum class MicroKind { Petal, Bud, Pebble, Crystal, Speck }

internal data class PondPlacedProp(
    val key: PondPropKey,
    val cx: Float,
    val cy: Float,
    val scale: Float,
    val rotDeg: Float,
    val flipX: Boolean,
    val alpha: Float,
    val phase: Float = 0f
)

internal data class MicroDetail(
    val x: Float,
    val y: Float,
    val r: Float,
    val rotRad: Float,
    val kind: MicroKind,
    val alpha: Float,
    val phase: Float
)

internal data class PondComposition(
    val submerged: List<PondPlacedProp>,
    val shore: List<PondPlacedProp>,
    val mid: List<PondPlacedProp>,
    val smallProps: List<PondPlacedProp>,
    val canopyMid: List<PondPlacedProp>,
    val canopyNear: List<PondPlacedProp>,
    val microDetails: List<MicroDetail>,
    val heavyTopRight: Boolean
)

private data class ClearQuery(
    val xMin: Float,
    val xSpan: Float,
    val yMin: Float,
    val ySpan: Float,
    val attempts: Int,
    val avoid: Pair<Float, Float>? = null
)

private data class NearbyQuery(val anchor: Pair<Float, Float>, val rx: Float, val ry: Float, val attempts: Int)

private data class MidAnchor(val pt: Pair<Float, Float>, val key: PondPropKey, val phase: Float)

private val FG_CANOPIES = listOf(
    PondPropKey.FgCanopyRound,
    PondPropKey.FgCanopyAiry,
    PondPropKey.FgCanopyRosette,
    PondPropKey.FgCanopyLobe,
    PondPropKey.FgCanopySunlit
)
private val FG_SHORES = listOf(PondPropKey.FgBouldersA, PondPropKey.FgBouldersB, PondPropKey.FgMossyRocks)
private val FG_REEDS = listOf(PondPropKey.FgReedsStar, PondPropKey.FgReedsFan, PondPropKey.FgReedsBroad)
private val MID_WATER = listOf(PondPropKey.MidLilypadA, PondPropKey.MidLilypadB)
private val MID_STONES = listOf(PondPropKey.MidSteppingStoneA, PondPropKey.MidSteppingStoneB)
private val MID_BLOSSOMS = listOf(PondPropKey.MidBlossomA, PondPropKey.MidBlossomB)
private val SMALL_TWIGS = listOf(PondPropKey.SmallTwigA, PondPropKey.SmallTwigB)
private val SMALL_PETALS = listOf(PondPropKey.SmallPetalsA, PondPropKey.SmallPetalsB, PondPropKey.SmallPetalsC)
private val SUBMERGED_POOL = listOf(
    PondPropKey.FgBouldersA,
    PondPropKey.FgBouldersB,
    PondPropKey.MidSteppingStoneA,
    PondPropKey.MidSteppingStoneB
)

private const val REF_W = 340f
private const val REF_H = 720f
private const val TWO_PI = (PI * 2.0).toFloat()

private class PondRng(seed: Int) {
    private var state: Int = if (seed == 0) 1 else seed

    fun next(): Float {
        state += 0x6d2b79f5
        var t = (state xor (state ushr 15)) * (1 or state)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        return ((t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0).toFloat()
    }

    fun <T> pick(items: List<T>): T = items[(next() * items.size).toInt().coerceIn(0, items.lastIndex)]
    fun bool(chance: Float = 0.5f): Boolean = next() < chance
    fun range(min: Float, span: Float): Float = min + next() * span
    fun angleDeg(): Float = (next() * 360f).toInt().toFloat()
}

private class CompositionBuilder(private val rng: PondRng, private val biome: PondBiomeSpec, spotIndex: Int) {
    val submerged = mutableListOf<PondPlacedProp>()
    val shore = mutableListOf<PondPlacedProp>()
    val mid = mutableListOf<PondPlacedProp>()
    val smallProps = mutableListOf<PondPlacedProp>()
    val canopyMid = mutableListOf<PondPlacedProp>()
    val canopyNear = mutableListOf<PondPlacedProp>()
    val microDetails = mutableListOf<MicroDetail>()
    val heavyTopRight = rng.bool()
    val heavyBotLeft = heavyTopRight

    private val spot = spotLayoutAt(spotIndex)
    private val dxPx = spot.duck.x * REF_W
    private val dyPx = spot.duck.y * REF_H
    private val fxPx = spot.frog.x * REF_W
    private val fyPx = spot.frog.y * REF_H

    fun isClearOfCompanions(nx: Float, ny: Float): Boolean {
        val px = nx * REF_W
        val py = ny * REF_H
        return hypot(px - dxPx, py - dyPx) > 0.25f * REF_W &&
            hypot(px - fxPx, py - fyPx) > 0.20f * REF_W
    }

    fun tryAddSmall(pool: List<PondPropKey>, x: Float, y: Float, scale: Float, alpha: Float = 0.90f) {
        if (!isClearOfCompanions(x, y)) return
        smallProps += PondPlacedProp(
            key = rng.pick(pool),
            cx = x,
            cy = y,
            scale = scale,
            rotDeg = rng.angleDeg(),
            flipX = rng.bool(),
            alpha = alpha,
            phase = rng.next() * TWO_PI
        )
    }

    fun addMidAccents(anchor: MidAnchor) {
        val wantsBlossom = (biome.isWater && anchor.key in MID_WATER && rng.bool(0.75f)) ||
            (!biome.isWater && !biome.isSnow && rng.bool(0.65f))
        if (wantsBlossom) {
            mid += PondPlacedProp(
                rng.pick(MID_BLOSSOMS),
                anchor.pt.first + rng.range(-0.018f, 0.036f),
                anchor.pt.second + rng.range(-0.012f, 0.024f),
                rng.range(0.15f, 0.03f),
                rng.angleDeg(),
                rng.bool(),
                0.96f,
                anchor.phase
            )
        }
        findNearbyClear(this, rng, NearbyQuery(anchor.pt, 0.09f, 0.05f, 16))?.let { pt ->
            tryAddSmall(SMALL_PETALS, pt.first, pt.second, rng.range(0.22f, 0.08f))
        }
        val twigSeason = biome.season in setOf(BiomeSeason.Autumn, BiomeSeason.Spring, BiomeSeason.Sakura)
        if ((!biome.isWater && !biome.isSnow) || twigSeason) {
            findNearbyClear(this, rng, NearbyQuery(anchor.pt, 0.12f, 0.06f, 16))?.let { pt ->
                tryAddSmall(SMALL_TWIGS, pt.first, pt.second, rng.range(0.26f, 0.08f), alpha = 0.88f)
            }
        }
    }

    fun addNearCanopies() {
        val edgeX = if (heavyTopRight) 1.08f else -0.08f
        canopyNear += PondPlacedProp(
            key = rng.pick(FG_CANOPIES),
            cx = edgeX,
            cy = rng.range(-0.04f, 0.06f),
            scale = rng.range(0.68f, 0.10f),
            rotDeg = rng.angleDeg(),
            flipX = rng.bool(),
            alpha = 0.94f
        )
        canopyNear += PondPlacedProp(
            key = rng.pick(FG_CANOPIES),
            cx = edgeX,
            cy = rng.range(0.28f, 0.16f),
            scale = rng.range(0.50f, 0.08f),
            rotDeg = rng.angleDeg(),
            flipX = rng.bool(),
            alpha = 0.92f
        )
    }

    fun addMicroCluster(cx: Float, cy: Float, count: Int, radiusNorm: Float) {
        repeat(count) {
            val ang = rng.next() * TWO_PI
            val dist = radiusNorm * rng.range(0.35f, 0.85f)
            val x = (cx + cos(ang) * dist).coerceIn(0.03f, 0.97f)
            val y = (cy + sin(ang) * dist * 0.65f).coerceIn(0.06f, 0.96f)
            if (isClearOfCompanions(x, y)) {
                microDetails += MicroDetail(
                    x = x,
                    y = y,
                    r = rng.range(1.7f, 1.6f),
                    rotRad = rng.next() * TWO_PI,
                    kind = pickMicroKind(),
                    alpha = rng.range(0.45f, 0.35f),
                    phase = rng.next() * TWO_PI
                )
            }
        }
    }

    private fun pickMicroKind(): MicroKind = when {
        biome.isWater -> rng.next().let { r ->
            when {
                r < 0.42f -> MicroKind.Petal
                r < 0.72f -> MicroKind.Bud
                else -> MicroKind.Pebble
            }
        }

        biome.isSnow -> MicroKind.Crystal

        else -> if (rng.bool(0.55f)) MicroKind.Petal else MicroKind.Speck
    }

    fun build(): PondComposition = PondComposition(
        submerged = submerged,
        shore = shore,
        mid = mid,
        smallProps = smallProps,
        canopyMid = canopyMid,
        canopyNear = canopyNear,
        microDetails = microDetails,
        heavyTopRight = heavyTopRight
    )
}

/** Deterministic 5-plane composition for [ground] on [daySeed], strictly clear of the companions at [spotIndex]. */
internal fun composePondDay(daySeed: Int, ground: BcPondGround, spotIndex: Int): PondComposition {
    val biome = biomeSpecFor(ground)
    val seed = daySeed * 9973 + ground.name.length * 131 + biome.season.name.first().code * 17
    val rng = PondRng(seed)
    val builder = CompositionBuilder(rng, biome, spotIndex)
    addSubmerged(builder, rng, biome)
    addShoreBanks(builder, rng)
    addMidCluster(builder, rng, biome)
    addCanopies(builder, rng)
    return builder.build()
}

private fun addSubmerged(b: CompositionBuilder, rng: PondRng, biome: PondBiomeSpec) {
    if (!biome.isWater) return
    repeat(if (rng.bool(0.65f)) 3 else 2) {
        b.submerged += PondPlacedProp(
            rng.pick(SUBMERGED_POOL),
            rng.range(0.18f, 0.64f),
            rng.range(0.22f, 0.56f),
            rng.range(0.30f, 0.14f),
            rng.angleDeg(),
            rng.bool(),
            rng.range(0.17f, 0.07f)
        )
    }
    b.submerged += PondPlacedProp(
        rng.pick(SUBMERGED_POOL),
        if (b.heavyBotLeft) rng.range(0.14f, 0.10f) else rng.range(0.76f, 0.10f),
        rng.range(0.80f, 0.08f),
        rng.range(0.36f, 0.10f),
        rng.angleDeg(),
        rng.bool(),
        0.20f
    )
}

private fun addShoreBanks(b: CompositionBuilder, rng: PondRng) {
    val left = b.heavyBotLeft
    b.shore += PondPlacedProp(
        rng.pick(FG_SHORES),
        if (left) rng.range(-0.01f, 0.06f) else rng.range(0.94f, 0.07f),
        rng.range(0.94f, 0.06f),
        rng.range(0.54f, 0.10f),
        rng.range(-20f, 40f),
        rng.bool(),
        0.97f,
        rng.next() * TWO_PI
    )
    b.shore += PondPlacedProp(
        PondPropKey.FgLogMossy,
        if (left) rng.range(0.18f, 0.07f) else rng.range(0.76f, 0.07f),
        rng.range(0.97f, 0.04f),
        rng.range(0.39f, 0.07f),
        if (left) rng.range(-66f, 20f) else rng.range(66f, 20f),
        !left,
        0.95f,
        rng.next() * TWO_PI
    )
    b.shore += PondPlacedProp(
        rng.pick(FG_REEDS),
        if (left) rng.range(-0.01f, 0.08f) else rng.range(0.92f, 0.09f),
        rng.range(0.78f, 0.08f),
        rng.range(0.40f, 0.08f),
        rng.range(-20f, 40f),
        rng.bool(),
        0.94f,
        rng.next() * TWO_PI
    )
    addShoreAccents(b, rng, left)
}

private fun addShoreAccents(b: CompositionBuilder, rng: PondRng, left: Boolean) {
    val blosBase = if (left) rng.range(0.12f, 0.06f) else rng.range(0.82f, 0.06f)
    repeat(if (rng.bool(0.55f)) 2 else 1) { idx ->
        b.shore += PondPlacedProp(
            rng.pick(MID_BLOSSOMS),
            blosBase + idx * if (left) 0.06f else -0.06f,
            rng.range(0.85f, 0.05f),
            rng.range(0.14f, 0.04f),
            rng.angleDeg(),
            rng.bool(),
            0.92f,
            rng.next() * TWO_PI
        )
    }
    addBankSmallProps(b, rng, left)
    b.shore += PondPlacedProp(
        rng.pick(FG_SHORES),
        if (left) rng.range(0.98f, 0.05f) else rng.range(-0.03f, 0.05f),
        rng.range(0.96f, 0.05f),
        rng.range(0.36f, 0.08f),
        rng.range(-20f, 40f),
        rng.bool(),
        0.95f,
        rng.next() * TWO_PI
    )
    if (rng.bool(0.65f)) {
        b.shore += PondPlacedProp(
            rng.pick(FG_REEDS),
            if (left) rng.range(0.98f, 0.05f) else rng.range(-0.03f, 0.05f),
            rng.range(0.85f, 0.05f),
            rng.range(0.30f, 0.06f),
            rng.range(-18f, 36f),
            rng.bool(),
            0.90f,
            rng.next() * TWO_PI
        )
    }
    b.shore += PondPlacedProp(
        rng.pick(FG_REEDS),
        if (left) rng.range(-0.04f, 0.05f) else rng.range(0.99f, 0.05f),
        rng.range(0.42f, 0.18f),
        rng.range(0.33f, 0.07f),
        rng.range(-18f, 36f),
        !left,
        0.91f,
        rng.next() * TWO_PI
    )
}

private fun addBankSmallProps(b: CompositionBuilder, rng: PondRng, left: Boolean) {
    repeat(if (rng.bool(0.55f)) 2 else 1) {
        val sx = if (left) rng.range(0.08f, 0.14f) else rng.range(0.78f, 0.14f)
        b.tryAddSmall(SMALL_PETALS, sx, rng.range(0.82f, 0.08f), rng.range(0.24f, 0.10f))
    }
    val tx = if (left) rng.range(0.14f, 0.10f) else rng.range(0.76f, 0.10f)
    b.tryAddSmall(SMALL_TWIGS, tx, rng.range(0.88f, 0.06f), rng.range(0.28f, 0.10f), alpha = 0.92f)
    repeat(if (rng.bool(0.60f)) 2 else 1) {
        val px = if (left) rng.range(0.10f, 0.15f) else rng.range(0.75f, 0.15f)
        b.tryAddSmall(MID_STONES, px, rng.range(0.86f, 0.08f), rng.range(0.13f, 0.03f), alpha = 0.88f)
    }
    if (rng.bool(0.65f)) {
        val lx = if (left) rng.range(0.85f, 0.09f) else rng.range(0.06f, 0.09f)
        val useStone = rng.bool(0.45f)
        val pool = if (useStone) MID_STONES else SMALL_PETALS
        val scale = if (useStone) rng.range(0.13f, 0.02f) else rng.range(0.24f, 0.08f)
        b.tryAddSmall(pool, lx, rng.range(0.84f, 0.07f), scale, alpha = 0.88f)
    }
    b.addMicroCluster(if (left) 0.15f else 0.85f, 0.84f, 3, 0.10f)
    b.addMicroCluster(if (left) 0.89f else 0.11f, 0.86f, 1, 0.08f)
}

private fun addMidCluster(b: CompositionBuilder, rng: PondRng, biome: PondBiomeSpec) {
    val primaryKey = if (biome.isWater) rng.pick(MID_WATER) else rng.pick(MID_STONES)
    val primaryScale = when {
        biome.isWater -> rng.range(0.32f, 0.06f)
        biome.isSnow -> rng.range(0.28f, 0.06f)
        else -> rng.range(0.30f, 0.06f)
    }
    val anchor = findClearPoint(b, rng, ClearQuery(0.20f, 0.60f, 0.26f, 0.44f, attempts = 50))
    if (anchor != null) {
        val phase = rng.next() * TWO_PI
        b.mid += PondPlacedProp(
            primaryKey,
            anchor.first,
            anchor.second,
            primaryScale,
            rng.angleDeg(),
            rng.bool(),
            0.90f,
            phase
        )
        addMidCompanion(b, rng, biome, MidAnchor(anchor, primaryKey, phase))
        b.addMicroCluster(anchor.first, anchor.second, 2, 0.10f)
    }
    val secKey = when {
        biome.isWater -> if (rng.bool()) PondPropKey.MidLeafSingle else rng.pick(MID_WATER)
        biome.isSnow -> rng.pick(MID_STONES)
        else -> if (rng.bool()) PondPropKey.MidMossClover else PondPropKey.MidLeafSingle
    }
    val secPt = findClearPoint(b, rng, ClearQuery(0.16f, 0.68f, 0.24f, 0.48f, attempts = 40, avoid = anchor))
    if (secPt != null) {
        val scale = if (secKey == PondPropKey.MidLeafSingle) rng.range(0.22f, 0.06f) else rng.range(0.24f, 0.06f)
        b.mid += PondPlacedProp(
            secKey,
            secPt.first,
            secPt.second,
            scale,
            rng.angleDeg(),
            rng.bool(),
            0.85f,
            rng.next() * TWO_PI
        )
        b.addMicroCluster(secPt.first, secPt.second, 2, 0.07f)
    }
}

private fun addMidCompanion(b: CompositionBuilder, rng: PondRng, biome: PondBiomeSpec, anchor: MidAnchor) {
    val compKey = when {
        biome.isWater -> rng.pick(MID_WATER)
        biome.isSnow -> PondPropKey.MidMossClover
        rng.bool(0.55f) -> PondPropKey.MidMossClover
        else -> rng.pick(MID_STONES)
    }
    val compScale = when {
        biome.isWater -> rng.range(0.20f, 0.05f)
        biome.isSnow -> rng.range(0.22f, 0.04f)
        else -> rng.range(0.20f, 0.05f)
    }
    findNearbyClear(b, rng, NearbyQuery(anchor.pt, 0.09f, 0.042f, 24))?.let { pt ->
        b.mid += PondPlacedProp(
            compKey,
            pt.first,
            pt.second,
            compScale,
            rng.angleDeg(),
            rng.bool(),
            0.88f,
            rng.next() * TWO_PI
        )
    }
    b.addMidAccents(anchor)
}

private fun addCanopies(b: CompositionBuilder, rng: PondRng) {
    val tr = b.heavyTopRight
    b.canopyMid += PondPlacedProp(
        key = rng.pick(FG_CANOPIES),
        cx = if (tr) rng.range(0.94f, 0.07f) else rng.range(-0.01f, 0.06f),
        cy = rng.range(-0.02f, 0.05f),
        scale = rng.range(0.66f, 0.10f),
        rotDeg = rng.angleDeg(),
        flipX = rng.bool(),
        alpha = 0.97f
    )
    b.canopyMid += PondPlacedProp(
        key = PondPropKey.FgBranchCurve,
        cx = if (tr) rng.range(0.78f, 0.10f) else rng.range(0.10f, 0.10f),
        cy = rng.range(0.05f, 0.07f),
        scale = rng.range(0.50f, 0.10f),
        rotDeg = rng.range(-18f, 36f),
        flipX = tr,
        alpha = 0.96f
    )
    b.canopyMid += PondPlacedProp(
        key = if (tr) rng.pick(FG_CANOPIES) else rng.pick(FG_REEDS),
        cx = if (tr) rng.range(0.98f, 0.07f) else rng.range(-0.03f, 0.07f),
        cy = rng.range(0.15f, 0.08f),
        scale = if (tr) rng.range(0.44f, 0.08f) else rng.range(0.34f, 0.08f),
        rotDeg = if (tr) rng.angleDeg() else rng.range(-20f, 40f),
        flipX = rng.bool(),
        alpha = 0.94f
    )
    b.canopyMid += PondPlacedProp(
        key = rng.pick(FG_CANOPIES),
        cx = if (tr) rng.range(-0.04f, 0.05f) else rng.range(0.99f, 0.05f),
        cy = rng.range(-0.05f, 0.05f),
        scale = rng.range(0.44f, 0.08f),
        rotDeg = rng.angleDeg(),
        flipX = rng.bool(),
        alpha = 0.93f
    )
    b.addNearCanopies()
}

private fun findClearPoint(b: CompositionBuilder, rng: PondRng, query: ClearQuery): Pair<Float, Float>? {
    repeat(query.attempts) {
        val nx = rng.range(query.xMin, query.xSpan)
        val ny = rng.range(query.yMin, query.ySpan)
        val avoid = query.avoid
        val farEnough = avoid == null || hypot((nx - avoid.first) * REF_W, (ny - avoid.second) * REF_H) >= 0.28f * REF_W
        if (farEnough && b.isClearOfCompanions(nx, ny)) return nx to ny
    }
    return null
}

private fun findNearbyClear(b: CompositionBuilder, rng: PondRng, query: NearbyQuery): Pair<Float, Float>? {
    repeat(query.attempts) {
        val ang = rng.next() * TWO_PI
        val cx = query.anchor.first + cos(ang) * query.rx
        val cy = query.anchor.second + sin(ang) * query.ry
        if (cx in 0.12f..0.88f && cy in 0.22f..0.74f && b.isClearOfCompanions(cx, cy)) return cx to cy
    }
    return null
}
