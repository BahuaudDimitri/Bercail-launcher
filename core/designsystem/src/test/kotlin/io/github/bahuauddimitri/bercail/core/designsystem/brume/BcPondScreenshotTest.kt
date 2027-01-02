package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** Software captures of key flat-geometric pond biomes so visual regressions are caught automatically. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BcPondScreenshotTest {
    private fun capture(
        name: String,
        ground: BcPondGround,
        moment: BcMoment = BcMoment.Day,
        weather: BcWeather = BcWeather.Clear,
        daySeed: Int = 1
    ) {
        val picture = ImageBitmap(WIDTH_PX, HEIGHT_PX)
        val comp = composePondDay(daySeed = daySeed, ground = ground, spotIndex = 0)
        val frame = PondFrame(POND_START_SECONDS, ground, weather, spotIndex = 0, moment = moment)
        CanvasDrawScope().draw(
            density = Density(PIXEL_9_DENSITY),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(picture),
            size = Size(WIDTH_PX.toFloat(), HEIGHT_PX.toFloat())
        ) { drawPond(frame, comp, rightVeil = true) }
        picture.asAndroidBitmap().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test
    fun `Étang d'été correspond à sa capture`() = capture("pond_summer", BcPondGround.SummerPond)

    @Test
    fun `Étang sakura correspond à sa capture`() = capture("pond_sakura", BcPondGround.SakuraPond, daySeed = 2)

    @Test
    fun `Clairière de printemps correspond à sa capture`() =
        capture("pond_spring_glade", BcPondGround.SpringGlade, daySeed = 3)

    @Test
    fun `Clairière d'hiver sous la neige correspond à sa capture`() =
        capture("pond_winter_snow", BcPondGround.WinterSnow, weather = BcWeather.Snow, daySeed = 1)

    @Test
    fun `Étang de nuit aux lucioles correspond à sa capture`() =
        capture("pond_night", BcPondGround.NightPond, moment = BcMoment.Evening, daySeed = 1)

    @Test
    fun `Étang d'été sous le vent correspond à sa capture`() =
        capture("pond_summer_wind", BcPondGround.SummerPond, weather = BcWeather.Wind, daySeed = 1)

    private companion object {
        const val PIXEL_9_DENSITY = 2.625f
        const val WIDTH_PX = 683
        const val HEIGHT_PX = 1365
    }
}
