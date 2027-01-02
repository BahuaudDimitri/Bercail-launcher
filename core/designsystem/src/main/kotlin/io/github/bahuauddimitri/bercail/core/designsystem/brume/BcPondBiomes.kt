@file:Suppress("MagicNumber") // Curated flat-geometric color palettes for all 12 seasonal biomes.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.graphics.Color
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment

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

internal data class PondGroundColors(
    val top: Color,
    val mid: Color,
    val deep: Color,
    val bottom: Color,
    val contour: Color,
    val shimmer: Color
)

internal data class PondBankColors(
    val shallow: Color,
    val earth: Color,
    val moss: Color,
    val mossLight: Color,
    val rockDark: Color,
    val rockMid: Color,
    val rockLight: Color,
    val rockSpeck: Color
)

internal data class PondFloraColors(
    val canopyDeep: Color,
    val canopyMid: Color,
    val canopyLight: Color,
    val canopyTip: Color,
    val branch: Color,
    val logDark: Color,
    val logMid: Color,
    val logGrain: Color,
    val logMoss: Color,
    val reedDark: Color,
    val reedLight: Color,
    val cattail: Color
)

internal data class PondMidColors(
    val pad: Color,
    val padLight: Color,
    val padDark: Color,
    val lotus: Color,
    val lotusInner: Color,
    val lotusOpen: Float,
    val blossom: Color,
    val petal: Color,
    val ripple: Color
)

internal data class PondLifeColors(
    val frog: Color,
    val frogLight: Color,
    val frogSpot: Color,
    val frogCheek: Color,
    val frogEye: Color,
    val duck: Color,
    val duckWing: Color,
    val beak: Color,
    val koiBody: Color,
    val koiSpot: Color,
    val minnow: Color,
    val insect: Color,
    val butterfly: Color
)

internal data class PondBiomeSpec(
    val season: BiomeSeason,
    val isWater: Boolean,
    val isNight: Boolean,
    val isSnow: Boolean,
    val sleep: Boolean,
    val fireflies: Boolean,
    val shadow: Color,
    val ground: PondGroundColors,
    val bank: PondBankColors,
    val flora: PondFloraColors,
    val mid: PondMidColors,
    val life: PondLifeColors
)

internal data class SunVector(val dx: Float, val dy: Float)

internal fun sunVectorFor(biome: PondBiomeSpec, moment: BcMoment): SunVector = when {
    biome.isNight -> SunVector(-0.58f, 0.81f)
    moment == BcMoment.Morning -> SunVector(0.78f, 0.62f)
    moment == BcMoment.Evening -> SunVector(-0.78f, 0.62f)
    else -> SunVector(0.30f, 0.95f)
}

internal fun biomeSpecFor(ground: BcPondGround): PondBiomeSpec = BIOME_SPECS.getValue(ground)

private val SPRING_LIFE = PondLifeColors(
    frog = Color(0xFF8AD06E),
    frogLight = Color(0xFFC4EE9E),
    frogSpot = Color(0xFF5D9E4A),
    frogCheek = Color(0xFFF49EA0),
    frogEye = Color(0xFF153435),
    duck = Color(0xFFFFF5CA),
    duckWing = Color(0xFFEAD09C),
    beak = Color(0xFFF6805B),
    koiBody = Color(0xFFFAF2E8),
    koiSpot = Color(0xFFF28E6B),
    minnow = Color(0x4074D0C6),
    insect = Color(0xFFAEECE2),
    butterfly = Color(0xFFFCE09C)
)

private val SUMMER_LIFE = PondLifeColors(
    frog = Color(0xFF84CA6E),
    frogLight = Color(0xFFBCE99D),
    frogSpot = Color(0xFF5D9E4C),
    frogCheek = Color(0xFFF49EA0),
    frogEye = Color(0xFF123133),
    duck = Color(0xFFFFF4C8),
    duckWing = Color(0xFFE7CD96),
    beak = Color(0xFFF6805B),
    koiBody = Color(0xFFFAF0E6),
    koiSpot = Color(0xFFF08866),
    minnow = Color(0x4262C8C6),
    insect = Color(0xFFAEECE2),
    butterfly = Color(0xFFF8C4A0)
)

private val SAKURA_LIFE = PondLifeColors(
    frog = Color(0xFF8AC482),
    frogLight = Color(0xFFBEE5AC),
    frogSpot = Color(0xFF5D925E),
    frogCheek = Color(0xFFF69EB2),
    frogEye = Color(0xFF1D273B),
    duck = Color(0xFFFFF2DC),
    duckWing = Color(0xFFE6CBB8),
    beak = Color(0xFFF48268),
    koiBody = Color(0xFFFCECF2),
    koiSpot = Color(0xFFEB849C),
    minnow = Color(0x3BB6C6E6),
    insect = Color(0xFFF8C4D8),
    butterfly = Color(0xFFFFD6E6)
)

private val AUTUMN_LIFE = PondLifeColors(
    frog = Color(0xFF94B26A),
    frogLight = Color(0xFFC4D690),
    frogSpot = Color(0xFF6A8449),
    frogCheek = Color(0xFFEE9482),
    frogEye = Color(0xFF24202B),
    duck = Color(0xFFFCEFD0),
    duckWing = Color(0xFFDEC296),
    beak = Color(0xFFF07D54),
    koiBody = Color(0xFFFAF0E2),
    koiSpot = Color(0xFFE67A4E),
    minnow = Color(0x38DAB89C),
    insect = Color(0xFFF6C28B),
    butterfly = Color(0xFFF6B882)
)

private val TWILIGHT_LIFE = PondLifeColors(
    frog = Color(0xFF79AD80),
    frogLight = Color(0xFFA8D4A6),
    frogSpot = Color(0xFF517D5A),
    frogCheek = Color(0xFFE698A8),
    frogEye = Color(0xFF162034),
    duck = Color(0xFFF3E5CA),
    duckWing = Color(0xFFCEBA9F),
    beak = Color(0xFFE88664),
    koiBody = Color(0xFFEAE0EC),
    koiSpot = Color(0xFFE68D8E),
    minnow = Color(0x38A4B4E8),
    insect = Color(0xFFC5BCFA),
    butterfly = Color(0xFFD6CEFF)
)

private val WINTER_LIFE = PondLifeColors(
    frog = Color(0xFF77A896),
    frogLight = Color(0xFFA8D0BE),
    frogSpot = Color(0xFF517E6F),
    frogCheek = Color(0xFFE09CA8),
    frogEye = Color(0xFF142434),
    duck = Color(0xFFF2EFE6),
    duckWing = Color(0xFFCAD0DA),
    beak = Color(0xFFE48466),
    koiBody = Color(0xFFE8F0FA),
    koiSpot = Color(0xFFDA8D82),
    minnow = Color.Transparent,
    insect = Color(0xFFC2DEFF),
    butterfly = Color(0xFFDCEEFF)
)

private val NIGHT_LIFE = PondLifeColors(
    frog = Color(0xFF6B9C74),
    frogLight = Color(0xFF9AC49B),
    frogSpot = Color(0xFF497352),
    frogCheek = Color(0xFFDC90A0),
    frogEye = Color(0xFF0E1C28),
    duck = Color(0xFFECE0C6),
    duckWing = Color(0xFFC2B196),
    beak = Color(0xFFDF7F60),
    koiBody = Color(0xFFDCE4F0),
    koiSpot = Color(0xFFD68C88),
    minnow = Color(0x3392BCE6),
    insect = Color(0xFFB4D4F8),
    butterfly = Color(0xFFC6E4FF)
)

private val BIOME_SPECS: Map<BcPondGround, PondBiomeSpec> = mapOf(
    BcPondGround.SpringPond to PondBiomeSpec(
        season = BiomeSeason.Spring,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = false,
        shadow = Color(0x5C06141A),
        ground = PondGroundColors(
            top = Color(0xFF112E36),
            mid = Color(0xFF18444B),
            deep = Color(0xFF20575B),
            bottom = Color(0xFF0E242B),
            contour = Color(0x1494E0CE),
            shimmer = Color(0x70D0F8EE)
        ),
        bank = PondBankColors(
            shallow = Color(0x3D4CA08C),
            earth = Color(0xFF1F4240),
            moss = Color(0xFF33735E),
            mossLight = Color(0xFF4D9878),
            rockDark = Color(0xFF26444B),
            rockMid = Color(0xFF3A5E64),
            rockLight = Color(0xFF567F82),
            rockSpeck = Color(0xFF82ACA9)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF1E4A44),
            canopyMid = Color(0xFF2F6E5C),
            canopyLight = Color(0xFF4E9876),
            canopyTip = Color(0xFF7CC294),
            branch = Color(0xFF263B38),
            logDark = Color(0xFF3E3330),
            logMid = Color(0xFF58473F),
            logGrain = Color(0xFF2B221F),
            logMoss = Color(0xFF4E926E),
            reedDark = Color(0xFF275A50),
            reedLight = Color(0xFF589C7B),
            cattail = Color(0xFF5E4235)
        ),
        mid = PondMidColors(
            pad = Color(0xFF449272),
            padLight = Color(0xFF68B88E),
            padDark = Color(0xFF265B4C),
            lotus = Color(0xFFF9E6B8),
            lotusInner = Color(0xFFFFF6DC),
            lotusOpen = 0.9f,
            blossom = Color(0xFFF6E8B8),
            petal = Color(0xFFF8E6BE),
            ripple = Color(0x70D0F8EE)
        ),
        life = SPRING_LIFE
    ),
    BcPondGround.SpringGlade to PondBiomeSpec(
        season = BiomeSeason.Spring,
        isWater = false,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = false,
        shadow = Color(0x66081410),
        ground = PondGroundColors(
            top = Color(0xFF182E28),
            mid = Color(0xFF224034),
            deep = Color(0xFF2C503E),
            bottom = Color(0xFF142620),
            contour = Color(0x149CE0A8),
            shimmer = Color(0x40D0F8DC)
        ),
        bank = PondBankColors(
            shallow = Color(0x2E54946A),
            earth = Color(0xFF1B362B),
            moss = Color(0xFF2B5B42),
            mossLight = Color(0xFF437F5C),
            rockDark = Color(0xFF2E4042),
            rockMid = Color(0xFF455D5E),
            rockLight = Color(0xFF6A8684),
            rockSpeck = Color(0xFF98B2AC)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF1A3E33),
            canopyMid = Color(0xFF2D6249),
            canopyLight = Color(0xFF4C8E64),
            canopyTip = Color(0xFF84BE82),
            branch = Color(0xFF2A3B31),
            logDark = Color(0xFF3A2E28),
            logMid = Color(0xFF58463B),
            logGrain = Color(0xFF2B211C),
            logMoss = Color(0xFF529864),
            reedDark = Color(0xFF265842),
            reedLight = Color(0xFF5EA674),
            cattail = Color(0xFF5E4638)
        ),
        mid = PondMidColors(
            pad = Color(0xFF4C6062),
            padLight = Color(0xFF708788),
            padDark = Color(0xFF304044),
            lotus = Color(0xFFF8E8B4),
            lotusInner = Color(0xFFFFF8DF),
            lotusOpen = 0.9f,
            blossom = Color(0xFFF9E8B8),
            petal = Color(0xFFF8E8B8),
            ripple = Color(0x40D0F8DC)
        ),
        life = SPRING_LIFE
    ),
    BcPondGround.SakuraPond to PondBiomeSpec(
        season = BiomeSeason.Sakura,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = false,
        shadow = Color(0x6B090C18),
        ground = PondGroundColors(
            top = Color(0xFF152132),
            mid = Color(0xFF1F3147),
            deep = Color(0xFF2A4059),
            bottom = Color(0xFF101928),
            contour = Color(0x14F4C4D4),
            shimmer = Color(0x6BF8D8E6)
        ),
        bank = PondBankColors(
            shallow = Color(0x33B092B6),
            earth = Color(0xFF2A2B42),
            moss = Color(0xFF484866),
            mossLight = Color(0xFF6E6688),
            rockDark = Color(0xFF2B3248),
            rockMid = Color(0xFF434C68),
            rockLight = Color(0xFF687392),
            rockSpeck = Color(0xFF929BB8)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF502F47),
            canopyMid = Color(0xFF824B68),
            canopyLight = Color(0xFFB8728F),
            canopyTip = Color(0xFFEEAECC),
            branch = Color(0xFF3B2836),
            logDark = Color(0xFF3A2C37),
            logMid = Color(0xFF58414F),
            logGrain = Color(0xFF2A1F28),
            logMoss = Color(0xFFB67794),
            reedDark = Color(0xFF433C5C),
            reedLight = Color(0xFF8E6F8E),
            cattail = Color(0xFF6E4C5E)
        ),
        mid = PondMidColors(
            pad = Color(0xFF447A78),
            padLight = Color(0xFF64A099),
            padDark = Color(0xFF274E50),
            lotus = Color(0xFFF8B6CA),
            lotusInner = Color(0xFFFFE4EE),
            lotusOpen = 1f,
            blossom = Color(0xFFFBC2D4),
            petal = Color(0xFFFBC2D4),
            ripple = Color(0x6BF8D8E6)
        ),
        life = SAKURA_LIFE
    ),
    BcPondGround.DawnPond to PondBiomeSpec(
        season = BiomeSeason.Dawn,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = false,
        shadow = Color(0x5E0C1722),
        ground = PondGroundColors(
            top = Color(0xFF152432),
            mid = Color(0xFF1F3646),
            deep = Color(0xFF2B4856),
            bottom = Color(0xFF111D29),
            contour = Color(0x14F6DEC8),
            shimmer = Color(0x70F8E4CC)
        ),
        bank = PondBankColors(
            shallow = Color(0x3376A4AA),
            earth = Color(0xFF223642),
            moss = Color(0xFF3B646B),
            mossLight = Color(0xFF5B8A8B),
            rockDark = Color(0xFF283A48),
            rockMid = Color(0xFF3E5566),
            rockLight = Color(0xFF627E8E),
            rockSpeck = Color(0xFF94AEBC)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF213C46),
            canopyMid = Color(0xFF365E66),
            canopyLight = Color(0xFF5B8886),
            canopyTip = Color(0xFF96BAAD),
            branch = Color(0xFF28363E),
            logDark = Color(0xFF3A3132),
            logMid = Color(0xFF584946),
            logGrain = Color(0xFF2A2324),
            logMoss = Color(0xFF5A8882),
            reedDark = Color(0xFF2E545C),
            reedLight = Color(0xFF729B98),
            cattail = Color(0xFF6B4C42)
        ),
        mid = PondMidColors(
            pad = Color(0xFF477E7B),
            padLight = Color(0xFF6BA69E),
            padDark = Color(0xFF295052),
            lotus = Color(0xFFFAD8C4),
            lotusInner = Color(0xFFFFF2E6),
            lotusOpen = 0.72f,
            blossom = Color(0xFFFBE2CE),
            petal = Color(0xFFFADCC8),
            ripple = Color(0x70F6E0C4)
        ),
        life = SPRING_LIFE
    ),
    BcPondGround.SummerPond to PondBiomeSpec(
        season = BiomeSeason.Summer,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = false,
        shadow = Color(0x66040F15),
        ground = PondGroundColors(
            top = Color(0xFF0A232D),
            mid = Color(0xFF0F3845),
            deep = Color(0xFF164E59),
            bottom = Color(0xFF081B24),
            contour = Color(0x1476DCD2),
            shimmer = Color(0x70C8F8F2)
        ),
        bank = PondBankColors(
            shallow = Color(0x3D42988A),
            earth = Color(0xFF1B3D3C),
            moss = Color(0xFF2B6858),
            mossLight = Color(0xFF428A70),
            rockDark = Color(0xFF1A3842),
            rockMid = Color(0xFF2B535E),
            rockLight = Color(0xFF4A7C86),
            rockSpeck = Color(0xFF74A6AC)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF123A38),
            canopyMid = Color(0xFF216154),
            canopyLight = Color(0xFF3B8F72),
            canopyTip = Color(0xFF6EC294),
            branch = Color(0xFF203533),
            logDark = Color(0xFF342A27),
            logMid = Color(0xFF514138),
            logGrain = Color(0xFF281F1C),
            logMoss = Color(0xFF41926C),
            reedDark = Color(0xFF1E5449),
            reedLight = Color(0xFF52A27E),
            cattail = Color(0xFF5C4034)
        ),
        mid = PondMidColors(
            pad = Color(0xFF39846A),
            padLight = Color(0xFF56A887),
            padDark = Color(0xFF205145),
            lotus = Color(0xFFF7B8C8),
            lotusInner = Color(0xFFFFE8DE),
            lotusOpen = 1f,
            blossom = Color(0xFFF8CAD6),
            petal = Color(0xFFF6B8C8),
            ripple = Color(0x70C8F8F2)
        ),
        life = SUMMER_LIFE
    ),
    BcPondGround.SummerGlade to PondBiomeSpec(
        season = BiomeSeason.Summer,
        isWater = false,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = false,
        shadow = Color(0x66061410),
        ground = PondGroundColors(
            top = Color(0xFF132A24),
            mid = Color(0xFF1B3C30),
            deep = Color(0xFF244C39),
            bottom = Color(0xFF10221C),
            contour = Color(0x1482D69E),
            shimmer = Color(0x40C6F4D4)
        ),
        bank = PondBankColors(
            shallow = Color(0x2E428A5E),
            earth = Color(0xFF173228),
            moss = Color(0xFF26563E),
            mossLight = Color(0xFF3E7A56),
            rockDark = Color(0xFF263B3D),
            rockMid = Color(0xFF3B5556),
            rockLight = Color(0xFF5D7E7B),
            rockSpeck = Color(0xFF8AAAA4)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF143A2F),
            canopyMid = Color(0xFF245C44),
            canopyLight = Color(0xFF40885E),
            canopyTip = Color(0xFF72B87A),
            branch = Color(0xFF23362C),
            logDark = Color(0xFF382C26),
            logMid = Color(0xFF544338),
            logGrain = Color(0xFF281F1A),
            logMoss = Color(0xFF468E5E),
            reedDark = Color(0xFF20523E),
            reedLight = Color(0xFF529E6E),
            cattail = Color(0xFF5A4234)
        ),
        mid = PondMidColors(
            pad = Color(0xFF445A5C),
            padLight = Color(0xFF668080),
            padDark = Color(0xFF2B3C3E),
            lotus = Color(0xFFF9E6B4),
            lotusInner = Color(0xFFFFF6DC),
            lotusOpen = 0.95f,
            blossom = Color(0xFFF8E6B4),
            petal = Color(0xFFF6E4B2),
            ripple = Color(0x40C6F4D4)
        ),
        life = SUMMER_LIFE
    ),
    BcPondGround.AutumnSunset to PondBiomeSpec(
        season = BiomeSeason.Sunset,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = false,
        shadow = Color(0x700E0A12),
        ground = PondGroundColors(
            top = Color(0xFF1C1B28),
            mid = Color(0xFF292838),
            deep = Color(0xFF363345),
            bottom = Color(0xFF15141F),
            contour = Color(0x14F2B480),
            shimmer = Color(0x66F8D6B2)
        ),
        bank = PondBankColors(
            shallow = Color(0x33BE865C),
            earth = Color(0xFF332626),
            moss = Color(0xFF5B4032),
            mossLight = Color(0xFF8A5C3E),
            rockDark = Color(0xFF302D39),
            rockMid = Color(0xFF4B4452),
            rockLight = Color(0xFF706572),
            rockSpeck = Color(0xFF9B8E9A)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF4A2726),
            canopyMid = Color(0xFF7D3C2E),
            canopyLight = Color(0xFFB85E3A),
            canopyTip = Color(0xFFE69A56),
            branch = Color(0xFF332020),
            logDark = Color(0xFF382622),
            logMid = Color(0xFF583C32),
            logGrain = Color(0xFF281A17),
            logMoss = Color(0xFFB2723C),
            reedDark = Color(0xFF58382E),
            reedLight = Color(0xFFC07E4A),
            cattail = Color(0xFF523026)
        ),
        mid = PondMidColors(
            pad = Color(0xFF6B7448),
            padLight = Color(0xFF96985C),
            padDark = Color(0xFF444C32),
            lotus = Color(0xFFF4C698),
            lotusInner = Color(0xFFFFE8CC),
            lotusOpen = 0.7f,
            blossom = Color(0xFFF6BE7E),
            petal = Color(0xFFE89658),
            ripple = Color(0x66F8D6B2)
        ),
        life = AUTUMN_LIFE
    ),
    BcPondGround.AutumnGlade to PondBiomeSpec(
        season = BiomeSeason.Autumn,
        isWater = false,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = false,
        shadow = Color(0x70100A08),
        ground = PondGroundColors(
            top = Color(0xFF26201D),
            mid = Color(0xFF352C25),
            deep = Color(0xFF44372C),
            bottom = Color(0xFF1D1816),
            contour = Color(0x14E8AE72),
            shimmer = Color(0x40F8D6B2)
        ),
        bank = PondBankColors(
            shallow = Color(0x2EB07648),
            earth = Color(0xFF2E221D),
            moss = Color(0xFF553B2B),
            mossLight = Color(0xFF7E5438),
            rockDark = Color(0xFF3C363A),
            rockMid = Color(0xFF584E50),
            rockLight = Color(0xFF7E706E),
            rockSpeck = Color(0xFFA89892)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF4B2520),
            canopyMid = Color(0xFF803C2A),
            canopyLight = Color(0xFFBD6036),
            canopyTip = Color(0xFFEB9C52),
            branch = Color(0xFF35211D),
            logDark = Color(0xFF3B2820),
            logMid = Color(0xFF5A3E30),
            logGrain = Color(0xFF2A1B16),
            logMoss = Color(0xFFB4743A),
            reedDark = Color(0xFF5C3C2A),
            reedLight = Color(0xFFC48244),
            cattail = Color(0xFF523024)
        ),
        mid = PondMidColors(
            pad = Color(0xFF564C4E),
            padLight = Color(0xFF7A6C6C),
            padDark = Color(0xFF3A3236),
            lotus = Color(0xFFF4C698),
            lotusInner = Color(0xFFFFE8CC),
            lotusOpen = 0.7f,
            blossom = Color(0xFFF6BC78),
            petal = Color(0xFFE89658),
            ripple = Color(0x40F8D6B2)
        ),
        life = AUTUMN_LIFE
    ),
    BcPondGround.TwilightPond to PondBiomeSpec(
        season = BiomeSeason.Twilight,
        isWater = true,
        isNight = false,
        isSnow = false,
        sleep = false,
        fireflies = true,
        shadow = Color(0x70060812),
        ground = PondGroundColors(
            top = Color(0xFF111528),
            mid = Color(0xFF1A213C),
            deep = Color(0xFF242E52),
            bottom = Color(0xFF0D1020),
            contour = Color(0x14B4A7F0),
            shimmer = Color(0x61C6BEF4)
        ),
        bank = PondBankColors(
            shallow = Color(0x2E746CA8),
            earth = Color(0xFF20223A),
            moss = Color(0xFF35375C),
            mossLight = Color(0xFF505082),
            rockDark = Color(0xFF232842),
            rockMid = Color(0xFF343B5E),
            rockLight = Color(0xFF4E5780),
            rockSpeck = Color(0xFF7C84AC)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF1E1D3B),
            canopyMid = Color(0xFF312E59),
            canopyLight = Color(0xFF4C467E),
            canopyTip = Color(0xFF766AA8),
            branch = Color(0xFF1E1C34),
            logDark = Color(0xFF2A253B),
            logMid = Color(0xFF3F3754),
            logGrain = Color(0xFF1C1829),
            logMoss = Color(0xFF515A84),
            reedDark = Color(0xFF2C3156),
            reedLight = Color(0xFF5C6494),
            cattail = Color(0xFF433858)
        ),
        mid = PondMidColors(
            pad = Color(0xFF3F6575),
            padLight = Color(0xFF598796),
            padDark = Color(0xFF243E4C),
            lotus = Color(0xFFE4B4CE),
            lotusInner = Color(0xFFF6DAE8),
            lotusOpen = 0.45f,
            blossom = Color(0xFFE8BCE0),
            petal = Color(0xFFE5B4C8),
            ripple = Color(0x61C6BEF4)
        ),
        life = TWILIGHT_LIFE
    ),
    BcPondGround.WinterSnow to PondBiomeSpec(
        season = BiomeSeason.Winter,
        isWater = false,
        isNight = false,
        isSnow = true,
        sleep = true,
        fireflies = false,
        shadow = Color(0x7A060C18),
        ground = PondGroundColors(
            top = Color(0xFF172233),
            mid = Color(0xFF203047),
            deep = Color(0xFF2A3F5B),
            bottom = Color(0xFF111A28),
            contour = Color(0x17D2E8FF),
            shimmer = Color(0x59D0E6FC)
        ),
        bank = PondBankColors(
            shallow = Color(0x29A8CCF0),
            earth = Color(0xFF1F2F45),
            moss = Color(0xFF334C68),
            mossLight = Color(0xFF5D7D9E),
            rockDark = Color(0xFF263548),
            rockMid = Color(0xFF3C5169),
            rockLight = Color(0xFF8CA6C0),
            rockSpeck = Color(0xFFD6E6F6)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF20344A),
            canopyMid = Color(0xFF33506C),
            canopyLight = Color(0xFF567996),
            canopyTip = Color(0xFFB8D2E8),
            branch = Color(0xFF263445),
            logDark = Color(0xFF2B3442),
            logMid = Color(0xFF435062),
            logGrain = Color(0xFF1E2530),
            logMoss = Color(0xFFB6CEE4),
            reedDark = Color(0xFF304960),
            reedLight = Color(0xFF82A4BE),
            cattail = Color(0xFF4C4A58)
        ),
        mid = PondMidColors(
            pad = Color(0xFF445C72),
            padLight = Color(0xFF7E9BB4),
            padDark = Color(0xFF293B4E),
            lotus = Color(0xFFD4E4F8),
            lotusInner = Color(0xFFF0F6FF),
            lotusOpen = 0.3f,
            blossom = Color(0xFFDCEBFF),
            petal = Color(0xFFDCEAFF),
            ripple = Color(0x59D0E6FC)
        ),
        life = WINTER_LIFE
    ),
    BcPondGround.NightPond to PondBiomeSpec(
        season = BiomeSeason.Night,
        isWater = true,
        isNight = true,
        isSnow = false,
        sleep = true,
        fireflies = true,
        shadow = Color(0x8503060E),
        ground = PondGroundColors(
            top = Color(0xFF090D18),
            mid = Color(0xFF0E1A2B),
            deep = Color(0xFF14263C),
            bottom = Color(0xFF070A13),
            contour = Color(0x1296C2EC),
            shimmer = Color(0x57B0D0F4)
        ),
        bank = PondBankColors(
            shallow = Color(0x2E407298),
            earth = Color(0xFF111E2E),
            moss = Color(0xFF1D374B),
            mossLight = Color(0xFF2E526B),
            rockDark = Color(0xFF162334),
            rockMid = Color(0xFF243850),
            rockLight = Color(0xFF3B5675),
            rockSpeck = Color(0xFF6485A8)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF0D1C2B),
            canopyMid = Color(0xFF162E42),
            canopyLight = Color(0xFF244861),
            canopyTip = Color(0xFF3E6E8A),
            branch = Color(0xFF111E2B),
            logDark = Color(0xFF1A2130),
            logMid = Color(0xFF2A344A),
            logGrain = Color(0xFF111622),
            logMoss = Color(0xFF2F5C72),
            reedDark = Color(0xFF183446),
            reedLight = Color(0xFF3A667E),
            cattail = Color(0xFF2A3044)
        ),
        mid = PondMidColors(
            pad = Color(0xFF2A505B),
            padLight = Color(0xFF3F6F79),
            padDark = Color(0xFF18313A),
            lotus = Color(0xFFC5B8DC),
            lotusInner = Color(0xFFE5DCF4),
            lotusOpen = 0.22f,
            blossom = Color(0xFFB8D4F6),
            petal = Color(0xFFD5C2DC),
            ripple = Color(0x57B0D0F4)
        ),
        life = NIGHT_LIFE
    ),
    BcPondGround.NightGlade to PondBiomeSpec(
        season = BiomeSeason.Night,
        isWater = false,
        isNight = true,
        isSnow = false,
        sleep = true,
        fireflies = true,
        shadow = Color(0x8A03060E),
        ground = PondGroundColors(
            top = Color(0xFF0C1420),
            mid = Color(0xFF122030),
            deep = Color(0xFF182C3E),
            bottom = Color(0xFF080E18),
            contour = Color(0x129AD4FF),
            shimmer = Color(0x40B0D0F4)
        ),
        bank = PondBankColors(
            shallow = Color(0x2942789A),
            earth = Color(0xFF122130),
            moss = Color(0xFF1F3A4E),
            mossLight = Color(0xFF325970),
            rockDark = Color(0xFF1A283A),
            rockMid = Color(0xFF2A3F56),
            rockLight = Color(0xFF456380),
            rockSpeck = Color(0xFF7498B8)
        ),
        flora = PondFloraColors(
            canopyDeep = Color(0xFF0E2030),
            canopyMid = Color(0xFF18344A),
            canopyLight = Color(0xFF28506B),
            canopyTip = Color(0xFF487A96),
            branch = Color(0xFF12202E),
            logDark = Color(0xFF1C2332),
            logMid = Color(0xFF2D384D),
            logGrain = Color(0xFF121824),
            logMoss = Color(0xFF336278),
            reedDark = Color(0xFF1B3A4C),
            reedLight = Color(0xFF3E6E84),
            cattail = Color(0xFF2C3246)
        ),
        mid = PondMidColors(
            pad = Color(0xFF2C4256),
            padLight = Color(0xFF486680),
            padDark = Color(0xFF1A2A3A),
            lotus = Color(0xFFC6E4FF),
            lotusInner = Color(0xFFEAF6FF),
            lotusOpen = 0.35f,
            blossom = Color(0xFFBCE2FF),
            petal = Color(0xFFC6E4FF),
            ripple = Color(0x40B0D0F4)
        ),
        life = NIGHT_LIFE
    )
)
