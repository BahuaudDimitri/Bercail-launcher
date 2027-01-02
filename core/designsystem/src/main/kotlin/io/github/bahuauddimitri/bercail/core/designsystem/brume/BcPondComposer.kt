@file:Suppress("MagicNumber") // Deterministic 5-plane flat-geometric daily composition.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal enum class PondMacroLayout { Cove, Strait, Archipelago }

internal enum class MicroKind { Petal, Bud, Pebble, Crystal, Speck }

internal data class PondPad(
    val cx: Float,
    val cy: Float,
    val radiusNorm: Float,
    val notchDeg: Float,
    val hasLotus: Boolean,
    val phase: Float
)

internal data class PondSubmergedStone(
    val cx: Float,
    val cy: Float,
    val rxNorm: Float,
    val ryNorm: Float,
    val rotDeg: Float
)

internal data class PondKelp(val cx: Float, val cy: Float, val heightNorm: Float, val phase: Float)

internal data class PondTuft(val cx: Float, val cy: Float, val scale: Float, val phase: Float, val hasFlower: Boolean)

internal data class PondShimmer(val cx: Float, val cy: Float, val lenNorm: Float, val phase: Float)

internal data class PondFishSpec(
    val baseX: Float,
    val baseY: Float,
    val vx: Float,
    val vy: Float,
    val sizeNorm: Float,
    val phase: Float,
    val isKoi: Boolean
)

internal data class PondPetalSpec(
    val baseX: Float,
    val baseY: Float,
    val rNorm: Float,
    val rotDeg: Float,
    val speed: Float,
    val phase: Float
)

internal data class PondCanopySpray(
    val edgeX: Float,
    val cy: Float,
    val baseAngleDeg: Float,
    val scale: Float,
    val phase: Float,
    val near: Boolean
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
    val macroLayout: PondMacroLayout,
    val heavyTopRight: Boolean,
    val pads: List<PondPad>,
    val submerged: List<PondSubmergedStone>,
    val kelps: List<PondKelp>,
    val tufts: List<PondTuft>,
    val shimmers: List<PondShimmer>,
    val minnows: List<PondFishSpec>,
    val kois: List<PondFishSpec>,
    val petals: List<PondPetalSpec>,
    val canopySprays: List<PondCanopySpray>,
    val microDetails: List<MicroDetail>
)

private const val REF_W = 360f
private const val REF_H = 780f
private const val TWO_PI = (PI * 2.0).toFloat()

private class PondRng(seed: Int) {
    private var state: Int = if (seed == 0) 1 else seed

    fun next(): Float {
        state += 0x6d2b79f5
        var t = (state xor (state ushr 15)) * (1 or state)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        return ((t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0).toFloat()
    }

    fun bool(chance: Float = 0.5f): Boolean = next() < chance
    fun range(min: Float, span: Float): Float = min + next() * span
    fun angleDeg(): Float = (next() * 360f).toInt().toFloat()
}

/** Deterministic 5-plane flat-geometric composition for [ground] on [daySeed], anchored around [spotIndex]. */
internal fun composePondDay(daySeed: Int, ground: BcPondGround, spotIndex: Int): PondComposition {
    val biome = biomeSpecFor(ground)
    val seed = daySeed * 9973 + ground.name.length * 131 + biome.season.name.first().code * 17
    val rng = PondRng(seed)
    val layouts = PondMacroLayout.entries
    val macroLayout = layouts[((daySeed % layouts.size) + layouts.size) % layouts.size]
    val heavyTopRight = ((daySeed and 1) == 1) xor rng.bool(0.25f)
    val spot = spotLayoutAt(spotIndex)

    return PondComposition(
        macroLayout = macroLayout,
        heavyTopRight = heavyTopRight,
        pads = buildPads(rng, spot, macroLayout, heavyTopRight),
        submerged = if (biome.isWater) buildSubmerged(rng, heavyTopRight) else emptyList(),
        kelps = if (biome.isWater) buildKelps(rng) else emptyList(),
        tufts = if (!biome.isWater && !biome.isSnow) buildTufts(rng) else emptyList(),
        shimmers = buildShimmers(rng),
        minnows = if (biome.isWater) buildMinnows(rng) else emptyList(),
        kois = if (biome.isWater) buildKois(rng) else emptyList(),
        petals = buildPetals(rng),
        canopySprays = buildCanopySprays(rng, heavyTopRight, macroLayout),
        microDetails = buildMicroDetails(rng, biome, spot)
    )
}

private fun buildPads(
    rng: PondRng,
    spot: PondSpotLayout,
    layout: PondMacroLayout,
    heavyTopRight: Boolean
): List<PondPad> {
    val shiftX = if (heavyTopRight) 0.015f else 0.04f
    val fx = spot.frog.x.coerceIn(0.22f, 0.56f)
    val fy = spot.frog.y.coerceIn(0.36f, 0.62f)
    val pads = mutableListOf(
        PondPad(fx, fy, 0.125f, rng.angleDeg(), hasLotus = false, phase = 0f),
        PondPad(
            (fx - 0.13f + rng.range(-0.02f, 0.04f)).coerceIn(0.18f, 0.66f),
            (fy + 0.09f).coerceIn(0.28f, 0.70f),
            0.088f,
            rng.angleDeg(),
            hasLotus = false,
            phase = 1.4f
        ),
        PondPad(
            (fx + 0.17f + shiftX).coerceIn(0.22f, 0.68f),
            (fy - 0.09f).coerceIn(0.26f, 0.66f),
            0.075f,
            rng.angleDeg(),
            hasLotus = true,
            phase = 2.5f
        ),
        PondPad(
            (fx - 0.11f + shiftX).coerceIn(0.16f, 0.64f),
            (fy - 0.10f).coerceIn(0.26f, 0.64f),
            0.062f,
            rng.angleDeg(),
            hasLotus = false,
            phase = 3.8f
        ),
        PondPad(
            (fx + 0.04f + shiftX).coerceIn(0.20f, 0.66f),
            (fy + 0.13f).coerceIn(0.30f, 0.72f),
            0.064f,
            rng.angleDeg(),
            hasLotus = true,
            phase = 4.6f
        )
    )
    if (layout == PondMacroLayout.Archipelago) {
        pads += PondPad(
            (fx + 0.21f).coerceIn(0.22f, 0.70f),
            (fy - 0.17f).coerceIn(0.25f, 0.62f),
            0.056f,
            rng.angleDeg(),
            hasLotus = true,
            phase = 5.1f
        )
        pads += PondPad(
            (fx + 0.20f).coerceIn(0.22f, 0.70f),
            (fy + 0.17f).coerceIn(0.30f, 0.74f),
            0.050f,
            rng.angleDeg(),
            hasLotus = false,
            phase = 2.9f
        )
    }
    return pads
}

private fun buildSubmerged(rng: PondRng, heavyTopRight: Boolean): List<PondSubmergedStone> = listOf(
    PondSubmergedStone(rng.range(0.18f, 0.12f), rng.range(0.42f, 0.10f), 0.068f, 0.042f, rng.range(-25f, 50f)),
    PondSubmergedStone(rng.range(0.50f, 0.14f), rng.range(0.62f, 0.10f), 0.078f, 0.048f, rng.range(-25f, 50f)),
    PondSubmergedStone(
        if (heavyTopRight) 0.42f else 0.52f,
        rng.range(0.30f, 0.08f),
        0.052f,
        0.034f,
        rng.range(-25f, 50f)
    )
)

private fun buildKelps(rng: PondRng): List<PondKelp> = listOf(
    PondKelp(rng.range(0.12f, 0.06f), rng.range(0.72f, 0.06f), 0.078f, rng.next() * TWO_PI),
    PondKelp(rng.range(0.16f, 0.06f), rng.range(0.75f, 0.05f), 0.058f, rng.next() * TWO_PI),
    PondKelp(rng.range(0.66f, 0.08f), rng.range(0.32f, 0.08f), 0.062f, rng.next() * TWO_PI),
    PondKelp(rng.range(0.48f, 0.10f), rng.range(0.76f, 0.06f), 0.064f, rng.next() * TWO_PI)
)

private fun buildTufts(rng: PondRng): List<PondTuft> = List(16) {
    PondTuft(
        cx = rng.range(0.10f, 0.78f),
        cy = rng.range(0.22f, 0.60f),
        scale = rng.range(0.72f, 0.55f),
        phase = rng.next() * TWO_PI,
        hasFlower = rng.bool(0.38f)
    )
}

private fun buildShimmers(rng: PondRng): List<PondShimmer> = List(14) {
    PondShimmer(
        cx = rng.range(0.09f, 0.78f),
        cy = rng.range(0.20f, 0.64f),
        lenNorm = rng.range(0.028f, 0.045f),
        phase = rng.next() * TWO_PI
    )
}

private fun buildMinnows(rng: PondRng): List<PondFishSpec> = List(6) { idx ->
    PondFishSpec(
        baseX = (0.10f + idx * 0.11f) % 0.72f,
        baseY = 0.58f + (idx % 3) * 0.055f + rng.range(-0.02f, 0.04f),
        vx = 0.042f + (idx % 3) * 0.008f,
        vy = -0.011f - (idx % 2) * 0.005f,
        sizeNorm = 0.021f + (idx % 3) * 0.0045f,
        phase = idx * 1.2f,
        isKoi = false
    )
}

private fun buildKois(rng: PondRng): List<PondFishSpec> = listOf(
    PondFishSpec(0.24f, 0.34f, 0.028f, 0.010f, 0.044f, rng.next() * TWO_PI, isKoi = true),
    PondFishSpec(0.64f, 0.70f, -0.026f, -0.011f, 0.040f, rng.next() * TWO_PI, isKoi = true)
)

private fun buildPetals(rng: PondRng): List<PondPetalSpec> = List(8) { idx ->
    PondPetalSpec(
        baseX = rng.next(),
        baseY = rng.next(),
        rNorm = 0.0075f + (idx % 3) * 0.0025f,
        rotDeg = rng.angleDeg(),
        speed = 0.014f + (idx % 3) * 0.006f,
        phase = rng.next() * TWO_PI
    )
}

private fun buildCanopySprays(rng: PondRng, heavyTopRight: Boolean, layout: PondMacroLayout): List<PondCanopySpray> {
    val hx = if (heavyTopRight) 1.03f else -0.03f
    val ox = if (heavyTopRight) -0.03f else 1.03f
    val list = mutableListOf(
        PondCanopySpray(hx, -0.01f, if (heavyTopRight) 146f else 34f, rng.range(1.00f, 0.14f), 0.2f, near = false),
        PondCanopySpray(hx, 0.035f, if (heavyTopRight) 165f else 15f, rng.range(1.08f, 0.14f), 1.1f, near = false),
        PondCanopySpray(hx, 0.125f, if (heavyTopRight) 158f else 22f, rng.range(0.90f, 0.14f), 2.3f, near = true),
        PondCanopySpray(ox, 0.008f, if (heavyTopRight) 24f else 156f, rng.range(0.74f, 0.12f), 1.9f, near = false)
    )
    if (layout != PondMacroLayout.Archipelago) {
        list += PondCanopySpray(
            hx,
            0.235f,
            if (heavyTopRight) 150f else 30f,
            rng.range(0.74f, 0.12f),
            3.4f,
            near = true
        )
    }
    return list
}

private fun buildMicroDetails(rng: PondRng, biome: PondBiomeSpec, spot: PondSpotLayout): List<MicroDetail> {
    val out = mutableListOf<MicroDetail>()
    val dxPx = spot.duck.x * REF_W
    val dyPx = spot.duck.y * REF_H
    val fxPx = spot.frog.x * REF_W
    val fyPx = spot.frog.y * REF_H
    repeat(18) {
        val x = rng.range(0.06f, 0.88f)
        val y = rng.range(0.18f, 0.78f)
        val px = x * REF_W
        val py = y * REF_H
        val clear = hypot(px - dxPx, py - dyPx) > 0.22f * REF_W && hypot(px - fxPx, py - fyPx) > 0.19f * REF_W
        if (clear) {
            val kind = when {
                biome.isSnow -> MicroKind.Crystal
                biome.isWater -> if (rng.bool(0.55f)) MicroKind.Petal else MicroKind.Bud
                else -> if (rng.bool(0.55f)) MicroKind.Petal else MicroKind.Speck
            }
            out += MicroDetail(
                x = x,
                y = y,
                r = rng.range(1.6f, 1.5f),
                rotRad = rng.next() * TWO_PI,
                kind = kind,
                alpha = rng.range(0.45f, 0.35f),
                phase = rng.next() * TWO_PI
            )
        }
    }
    if (out.isEmpty()) {
        out += MicroDetail(0.10f, 0.86f, 2f, 0f, MicroKind.Petal, 0.55f, 0f)
    }
    return out
}
