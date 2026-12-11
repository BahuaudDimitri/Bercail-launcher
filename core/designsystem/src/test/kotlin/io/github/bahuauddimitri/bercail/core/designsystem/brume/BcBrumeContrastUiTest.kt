package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isGreaterThanOrEqualTo
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** Checks that the right-edge readability veil keeps timeline labels at WCAG AA contrast (4.5:1) over Brume. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BcBrumeContrastUiTest {
    private fun worstTimelineContrast(draw: DrawScope.() -> Unit): Float {
        val picture = ImageBitmap(WIDTH_PX, HEIGHT_PX)
        CanvasDrawScope().draw(
            density = Density(PIXEL_9_DENSITY),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(picture),
            size = Size(WIDTH_PX.toFloat(), HEIGHT_PX.toFloat()),
            block = draw
        )
        val pixels = picture.toPixelMap()
        val labelLuminance = BcColors.textMuted.luminance()
        var worst = Float.MAX_VALUE
        for (yDp in TIMELINE_Y_DP) {
            val y = (yDp * PIXEL_9_DENSITY).roundToInt()
            for (insetDp in LABEL_INSETS_DP) {
                val x = WIDTH_PX - (insetDp * PIXEL_9_DENSITY).roundToInt()
                val ratio = contrastRatio(labelLuminance, pixels[x, y].luminance())
                if (ratio < worst) worst = ratio
            }
        }
        return worst
    }

    private fun contrastRatio(first: Float, second: Float): Float {
        val lighter = max(first, second)
        val darker = min(first, second)
        return (lighter + CONTRAST_OFFSET) / (darker + CONTRAST_OFFSET)
    }

    @Test
    fun `le voile latéral garde les libellés du fil lisibles sur toutes les teintes de Brume`() {
        val palettes = listOf(
            BcBrumeColors.Morning,
            BcBrumeColors.Day,
            BcBrumeColors.Evening,
            BcBrumeColors.of(Color.White, Color.White)
        )
        palettes.forEach { palette ->
            val worst = worstTimelineContrast {
                drawBrume(BRUME_START_SECONDS, palette, BcWeather.Clear, night = false, rightVeil = true)
            }
            assertThat(worst).isGreaterThanOrEqualTo(MIN_CONTRAST)
        }
    }

    @Test
    fun `le voile latéral garde les libellés du fil lisibles sur une image blanche`() {
        val worst = worstTimelineContrast {
            drawRect(Color.White)
            drawWallpaperVeil(rightVeil = true)
        }

        assertThat(worst).isGreaterThanOrEqualTo(MIN_CONTRAST)
    }

    private companion object {
        const val WIDTH_PX = 1080
        const val HEIGHT_PX = 2424
        const val PIXEL_9_DENSITY = 2.625f
        const val CONTRAST_OFFSET = 0.05f
        const val MIN_CONTRAST = 4.5f
        val TIMELINE_Y_DP = listOf(310, 420, 500, 575)
        val LABEL_INSETS_DP = listOf(35, 85, 130)
    }
}
