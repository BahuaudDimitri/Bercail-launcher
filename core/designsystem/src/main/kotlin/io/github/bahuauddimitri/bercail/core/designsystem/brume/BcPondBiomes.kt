@file:Suppress("MagicNumber") // Exact curated palettes and recolor profiles from the validated biome composer.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import io.github.bahuauddimitri.bercail.core.designsystem.R
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment

internal enum class PondGroundKey(@param:DrawableRes val resId: Int) {
    Water(R.drawable.bc_ground_water),
    Grass(R.drawable.bc_ground_grass),
    Snow(R.drawable.bc_ground_snow),
    Night(R.drawable.bc_ground_night)
}

internal enum class PropCategory(val targetAlbedoLum: Float) {
    Foliage(0.42f),
    Stone(0.48f),
    Accent(0.46f),
    Blossom(0.74f)
}

internal enum class PondPropKey(
    @param:DrawableRes val resId: Int,
    val category: PropCategory,
    val sizeBoost: Float = 1f
) {
    FgCanopyRound(R.drawable.bc_prop_fg_canopy_round, PropCategory.Foliage, 4f / 3f),
    FgCanopyAiry(R.drawable.bc_prop_fg_canopy_airy, PropCategory.Foliage, 4f / 3f),
    FgCanopyRosette(R.drawable.bc_prop_fg_canopy_rosette, PropCategory.Foliage, 4f / 3f),
    FgCanopyLobe(R.drawable.bc_prop_fg_canopy_lobe, PropCategory.Foliage, 4f / 3f),
    FgCanopySunlit(R.drawable.bc_prop_fg_canopy_sunlit, PropCategory.Foliage, 4f / 3f),
    FgBouldersA(R.drawable.bc_prop_fg_boulders_a, PropCategory.Stone, 4f / 3f),
    FgBouldersB(R.drawable.bc_prop_fg_boulders_b, PropCategory.Stone, 4f / 3f),
    FgMossyRocks(R.drawable.bc_prop_fg_mossy_rocks, PropCategory.Stone, 4f / 3f),
    FgBranchCurve(R.drawable.bc_prop_fg_branch_curve, PropCategory.Foliage, 4f / 3f),
    FgReedsStar(R.drawable.bc_prop_fg_reeds_star, PropCategory.Accent, 4f / 3f),
    FgReedsFan(R.drawable.bc_prop_fg_reeds_fan, PropCategory.Accent, 4f / 3f),
    FgReedsBroad(R.drawable.bc_prop_fg_reeds_broad, PropCategory.Accent, 4f / 3f),
    FgLogMossy(R.drawable.bc_prop_fg_log_mossy, PropCategory.Stone, 4f / 3f),
    MidSteppingStoneA(R.drawable.bc_prop_mid_stepping_stone_a, PropCategory.Stone),
    MidSteppingStoneB(R.drawable.bc_prop_mid_stepping_stone_b, PropCategory.Stone),
    MidMossClover(R.drawable.bc_prop_mid_moss_clover, PropCategory.Foliage),
    MidLilypadA(R.drawable.bc_prop_mid_lilypad_a, PropCategory.Foliage),
    MidLilypadB(R.drawable.bc_prop_mid_lilypad_b, PropCategory.Foliage),
    MidLeafSingle(R.drawable.bc_prop_mid_leaf_single, PropCategory.Accent),
    MidBlossomA(R.drawable.bc_prop_mid_blossom_a, PropCategory.Blossom),
    MidBlossomB(R.drawable.bc_prop_mid_blossom_b, PropCategory.Blossom),
    SmallTwigA(R.drawable.bc_prop_small_twig_a, PropCategory.Foliage),
    SmallTwigB(R.drawable.bc_prop_small_twig_b, PropCategory.Foliage),
    SmallPetalsA(R.drawable.bc_prop_small_petals_a, PropCategory.Blossom),
    SmallPetalsB(R.drawable.bc_prop_small_petals_b, PropCategory.Blossom),
    SmallPetalsC(R.drawable.bc_prop_small_petals_c, PropCategory.Blossom)
}

internal enum class BiomeSeason {
    Spring,
    Sakura,
    Dawn,
    Summer,
    Autumn,
    Sunset,
    Twilight,
    Winter,
    Night
}

internal data class RecolorProfile(
    val hueDeg: Float,
    val sat: Float,
    val lum: Float,
    val tint: Color,
    val tintAlpha: Float
)

internal data class PropRecolorSet(
    val foliage: RecolorProfile,
    val stone: RecolorProfile,
    val accent: RecolorProfile,
    val blossom: RecolorProfile
) {
    fun forCategory(category: PropCategory): RecolorProfile = when (category) {
        PropCategory.Foliage -> foliage
        PropCategory.Stone -> stone
        PropCategory.Accent -> accent
        PropCategory.Blossom -> blossom
    }
}

internal data class BiomeGlow(val cx: Float, val cy: Float, val radiusFactor: Float, val color: Color, val alpha: Float)

internal data class PondBiomeSpec(
    val groundKey: PondGroundKey,
    val groundRecolor: RecolorProfile,
    val season: BiomeSeason,
    val isWater: Boolean,
    val isNight: Boolean,
    val isSnow: Boolean,
    val sleep: Boolean,
    val groundMid: Color,
    val glow: BiomeGlow,
    val shadow: Color,
    val companionTint: Color,
    val props: PropRecolorSet
)

internal data class SunVector(val dx: Float, val dy: Float)

internal fun sunVectorFor(biome: PondBiomeSpec, moment: BcMoment): SunVector = when {
    biome.isNight -> SunVector(-0.58f, 0.81f)
    moment == BcMoment.Morning -> SunVector(0.78f, 0.62f)
    moment == BcMoment.Evening -> SunVector(-0.78f, 0.62f)
    else -> SunVector(0.30f, 0.95f)
}

internal fun biomeSpecFor(ground: BcPondGround): PondBiomeSpec = BIOME_SPECS.getValue(ground)

private fun profile(hueDeg: Float, sat: Float, lum: Float, tintHex: Long, tintAlpha: Float) =
    RecolorProfile(hueDeg, sat, lum, Color(tintHex), tintAlpha)

private val BIOME_SPECS: Map<BcPondGround, PondBiomeSpec> = mapOf(
    BcPondGround.SpringPond to PondBiomeSpec(
        groundKey = PondGroundKey.Water,
        groundRecolor = profile(-4f, 0.92f, 1.06f, 0xFFBCECE0, 0.16f),
        season = BiomeSeason.Spring,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFF89D7C5),
        glow = BiomeGlow(0.56f, 0.36f, 0.52f, Color(0xFFFFF6D6), 0.42f),
        shadow = Color(0xFF1D5A5B),
        companionTint = Color(0x14F6FFE0),
        props = PropRecolorSet(
            foliage = profile(2f, 1.04f, 1.10f, 0xFFB6EAB6, 0.22f),
            stone = profile(12f, 0.52f, 1.24f, 0xFFD8E8E4, 0.30f),
            accent = profile(14f, 1.02f, 1.12f, 0xFFBCE892, 0.30f),
            blossom = profile(14f, 0.55f, 1.08f, 0xFFF4F2D4, 0.46f)
        )
    ),
    BcPondGround.SpringGlade to PondBiomeSpec(
        groundKey = PondGroundKey.Grass,
        groundRecolor = profile(4f, 1.04f, 1.04f, 0xFFC2EA98, 0.14f),
        season = BiomeSeason.Spring,
        isWater = false,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFF9AD27F),
        glow = BiomeGlow(0.48f, 0.45f, 0.50f, Color(0xFFFFFCD2), 0.42f),
        shadow = Color(0xFF245448),
        companionTint = Color(0x14F6FFD6),
        props = PropRecolorSet(
            foliage = profile(4f, 1.08f, 1.12f, 0xFFDAF6B2, 0.20f),
            stone = profile(14f, 0.50f, 1.22f, 0xFFE4EED4, 0.26f),
            accent = profile(14f, 1.04f, 1.12f, 0xFFC2EC8A, 0.30f),
            blossom = profile(14f, 0.55f, 1.08f, 0xFFF6F4D6, 0.46f)
        )
    ),
    BcPondGround.SakuraPond to PondBiomeSpec(
        groundKey = PondGroundKey.Water,
        groundRecolor = profile(28f, 0.62f, 0.96f, 0xFFC2D0DC, 0.28f),
        season = BiomeSeason.Sakura,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFF98B8C2),
        glow = BiomeGlow(0.58f, 0.34f, 0.54f, Color(0xFFFFE0EA), 0.44f),
        shadow = Color(0xFF3C3654),
        companionTint = Color(0x24FFD6E4),
        props = PropRecolorSet(
            foliage = profile(-118f, 0.68f, 1.18f, 0xFFF2B6C8, 0.60f),
            stone = profile(150f, 0.26f, 1.04f, 0xFFB0A6BC, 0.38f),
            accent = profile(-112f, 0.74f, 1.16f, 0xFFF8C2D4, 0.62f),
            blossom = profile(-16f, 0.78f, 1.12f, 0xFFFFD8E4, 0.54f)
        )
    ),
    BcPondGround.DawnPond to PondBiomeSpec(
        groundKey = PondGroundKey.Water,
        groundRecolor = profile(18f, 0.42f, 1.12f, 0xFFD8E0F0, 0.34f),
        season = BiomeSeason.Dawn,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFFB2CCD8),
        glow = BiomeGlow(0.36f, 0.28f, 0.56f, Color(0xFFFFECD6), 0.48f),
        shadow = Color(0xFF3A5468),
        companionTint = Color(0x1FFFF0E4),
        props = PropRecolorSet(
            foliage = profile(16f, 0.46f, 1.06f, 0xFF9AC0C4, 0.36f),
            stone = profile(140f, 0.20f, 1.14f, 0xFFCCD4E2, 0.38f),
            accent = profile(10f, 0.52f, 1.12f, 0xFFE8DACE, 0.40f),
            blossom = profile(4f, 0.42f, 1.14f, 0xFFFFF4EA, 0.52f)
        )
    ),
    BcPondGround.SummerPond to PondBiomeSpec(
        groundKey = PondGroundKey.Water,
        groundRecolor = profile(0f, 1.04f, 1.00f, 0xFFF0FAE2, 0.04f),
        season = BiomeSeason.Summer,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFF5FC5BC),
        glow = BiomeGlow(0.64f, 0.34f, 0.50f, Color(0xFFFFF6C2), 0.48f),
        shadow = Color(0xFF144B52),
        companionTint = Color(0x12F8FFE0),
        props = PropRecolorSet(
            foliage = profile(8f, 1.06f, 1.08f, 0xFFBAECB0, 0.20f),
            stone = profile(16f, 0.40f, 1.26f, 0xFFECE2CA, 0.32f),
            accent = profile(18f, 1.04f, 1.12f, 0xFFAAE48A, 0.26f),
            blossom = profile(16f, 0.52f, 1.08f, 0xFFF8F2CA, 0.48f)
        )
    ),
    BcPondGround.SummerGlade to PondBiomeSpec(
        groundKey = PondGroundKey.Grass,
        groundRecolor = profile(8f, 1.12f, 0.95f, 0xFF80C260, 0.18f),
        season = BiomeSeason.Summer,
        isWater = false,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFF88C764),
        glow = BiomeGlow(0.56f, 0.40f, 0.48f, Color(0xFFFFF8C4), 0.46f),
        shadow = Color(0xFF153E48),
        companionTint = Color(0x17FFF8C6),
        props = PropRecolorSet(
            foliage = profile(6f, 1.08f, 1.04f, 0xFFBEE876, 0.16f),
            stone = profile(12f, 0.46f, 1.20f, 0xFFEEE4BC, 0.28f),
            accent = profile(10f, 1.04f, 1.08f, 0xFFB2E070, 0.24f),
            blossom = profile(16f, 0.54f, 1.08f, 0xFFF8F0C6, 0.48f)
        )
    ),
    BcPondGround.AutumnSunset to PondBiomeSpec(
        groundKey = PondGroundKey.Water,
        groundRecolor = profile(-145f, 0.72f, 1.02f, 0xFFE09E86, 0.48f),
        season = BiomeSeason.Sunset,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFFC48476),
        glow = BiomeGlow(0.54f, 0.36f, 0.58f, Color(0xFFFFE0A8), 0.52f),
        shadow = Color(0xFF462A42),
        companionTint = Color(0x29FFC694),
        props = PropRecolorSet(
            foliage = profile(-76f, 0.88f, 0.96f, 0xFFCC6C4E, 0.48f),
            stone = profile(-26f, 0.34f, 0.92f, 0xFF8A6A76, 0.40f),
            accent = profile(-68f, 0.96f, 1.06f, 0xFFF2A25C, 0.50f),
            blossom = profile(-4f, 0.68f, 1.12f, 0xFFFFE0AE, 0.54f)
        )
    ),
    BcPondGround.AutumnGlade to PondBiomeSpec(
        groundKey = PondGroundKey.Grass,
        groundRecolor = profile(-56f, 1.02f, 0.84f, 0xFFBC8E4A, 0.42f),
        season = BiomeSeason.Autumn,
        isWater = false,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFFA48652),
        glow = BiomeGlow(0.52f, 0.44f, 0.50f, Color(0xFFFFE09C), 0.38f),
        shadow = Color(0xFF362520),
        companionTint = Color(0x24FFC67C),
        props = PropRecolorSet(
            foliage = profile(-82f, 1.24f, 1.06f, 0xFFE4762A, 0.44f),
            stone = profile(-6f, 0.76f, 1.04f, 0xFFA87656, 0.24f),
            accent = profile(-74f, 1.26f, 1.12f, 0xFFF07E2E, 0.46f),
            blossom = profile(-4f, 0.80f, 0.98f, 0xFFECB870, 0.50f)
        )
    ),
    BcPondGround.TwilightPond to PondBiomeSpec(
        groundKey = PondGroundKey.Water,
        groundRecolor = profile(68f, 0.64f, 0.78f, 0xFF6C68A8, 0.46f),
        season = BiomeSeason.Twilight,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        groundMid = Color(0xFF5A5692),
        glow = BiomeGlow(0.64f, 0.28f, 0.56f, Color(0xFFFFCEBA), 0.40f),
        shadow = Color(0xFF1E1B42),
        companionTint = Color(0x33BAA4EC),
        props = PropRecolorSet(
            foliage = profile(98f, 0.58f, 0.80f, 0xFF56528E, 0.46f),
            stone = profile(126f, 0.34f, 0.86f, 0xFF706A98, 0.44f),
            accent = profile(138f, 0.56f, 0.96f, 0xFFC092D0, 0.48f),
            blossom = profile(-10f, 0.62f, 1.10f, 0xFFFFE0D4, 0.52f)
        )
    ),
    BcPondGround.WinterSnow to PondBiomeSpec(
        groundKey = PondGroundKey.Snow,
        groundRecolor = profile(0f, 0.85f, 1.04f, 0xFFD4E0F6, 0.16f),
        season = BiomeSeason.Winter,
        isWater = false,
        isNight = false,
        isSnow = true,
        sleep = true,
        groundMid = Color(0xFF657B9E),
        glow = BiomeGlow(0.46f, 0.24f, 0.58f, Color(0xFFE0ECFF), 0.34f),
        shadow = Color(0xFF23304C),
        companionTint = Color(0x3DB0CAF8),
        props = PropRecolorSet(
            foliage = profile(26f, 0.78f, 0.84f, 0xFF386272, 0.24f),
            stone = profile(120f, 0.34f, 0.74f, 0xFF4A5870, 0.34f),
            accent = profile(-66f, 0.72f, 0.90f, 0xFFB8805C, 0.32f),
            blossom = profile(160f, 0.24f, 1.02f, 0xFFD4E0F4, 0.52f)
        )
    ),
    BcPondGround.NightPond to PondBiomeSpec(
        groundKey = PondGroundKey.Night,
        groundRecolor = profile(0f, 1.00f, 0.96f, 0xFF0E223A, 0.10f),
        season = BiomeSeason.Night,
        isWater = true,
        isNight = true,
        isSnow = false,
        sleep = true,
        groundMid = Color(0xFF132940),
        glow = BiomeGlow(0.74f, 0.16f, 0.55f, Color(0xFFA2D4FF), 0.28f),
        shadow = Color(0xFF060E18),
        companionTint = Color(0x5C2A5692),
        props = PropRecolorSet(
            foliage = profile(86f, 0.68f, 0.62f, 0xFF1A3E6C, 0.58f),
            stone = profile(112f, 0.50f, 0.66f, 0xFF20426C, 0.54f),
            accent = profile(120f, 0.44f, 0.60f, 0xFF244672, 0.58f),
            blossom = profile(160f, 0.36f, 0.86f, 0xFFB0D4F6, 0.54f)
        )
    ),
    BcPondGround.NightGlade to PondBiomeSpec(
        groundKey = PondGroundKey.Grass,
        groundRecolor = profile(64f, 0.62f, 0.38f, 0xFF142C4A, 0.58f),
        season = BiomeSeason.Night,
        isWater = false,
        isNight = true,
        isSnow = false,
        sleep = true,
        groundMid = Color(0xFF18334C),
        glow = BiomeGlow(0.50f, 0.42f, 0.52f, Color(0xFFA4DAFF), 0.34f),
        shadow = Color(0xFF07101C),
        companionTint = Color(0x52305C9A),
        props = PropRecolorSet(
            foliage = profile(82f, 0.64f, 0.64f, 0xFF1C426C, 0.56f),
            stone = profile(112f, 0.44f, 0.72f, 0xFF36587E, 0.52f),
            accent = profile(100f, 0.52f, 0.68f, 0xFF2A567A, 0.54f),
            blossom = profile(150f, 0.46f, 1.06f, 0xFFCEF2FF, 0.56f)
        )
    )
)
