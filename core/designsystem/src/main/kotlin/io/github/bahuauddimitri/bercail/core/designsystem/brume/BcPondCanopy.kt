@file:Suppress("MagicNumber") // Botanical almond-leaf-fan canopy sprays and cast shadows.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.sin

internal fun DrawScope.drawCanopyFraming(
    t: Float,
    comp: PondComposition,
    biome: PondBiomeSpec,
    weather: BcWeather,
    sun: SunVector,
    shadowsOnly: Boolean
) {
    val unit = size.width / 360f
    val wind = if (weather == BcWeather.Wind) 2.8f else 1.0f
    comp.canopySprays.forEach { spray ->
        val amp = if (spray.near) 2.3f else 1.8f
        val gust = if (weather == BcWeather.Wind) windGustAt(t, spray.phase) else 0f
        val leanDir = if (spray.edgeX > 0.5f) -1f else 1f
        val swayDeg = sin(t * (0.95f + spray.phase * 0.1f) * wind + spray.phase) * amp * wind + gust * 11f * leanDir
        val shift = if (shadowsOnly) {
            val dist = if (spray.near) 24f else 16f
            Offset(sun.dx * dist * unit, sun.dy * dist * unit)
        } else {
            Offset.Zero
        }
        val origin = Offset(spray.edgeX * size.width + shift.x, spray.cy * size.height + shift.y)
        drawLeafSpray(origin, spray.baseAngleDeg + swayDeg, spray.scale * unit, biome, shadowsOnly)
    }
}

private fun DrawScope.drawLeafSpray(
    origin: Offset,
    angleDeg: Float,
    scale: Float,
    biome: PondBiomeSpec,
    shadowOnly: Boolean
) {
    withTransform({
        translate(origin.x, origin.y)
        rotate(angleDeg, Offset.Zero)
        scale(scale, scale, Offset.Zero)
    }) {
        val twig = Path().apply {
            moveTo(0f, 0f)
            quadraticTo(42f, -6f, 86f, 6f)
        }
        val twigColor = if (shadowOnly) biome.shadow else biome.flora.branch
        drawPath(twig, twigColor, style = Stroke(3.2f, cap = StrokeCap.Round))
        SPRAY_LEAVES.forEach { leaf ->
            val col = when {
                shadowOnly -> biome.shadow
                leaf.tier == 0 -> biome.flora.canopyDeep
                leaf.tier == 1 -> biome.flora.canopyMid
                leaf.tier == 2 -> biome.flora.canopyLight
                else -> biome.flora.canopyTip
            }
            withTransform({
                translate(leaf.x, leaf.y)
                rotate(leaf.deg, Offset.Zero)
            }) {
                drawAlmondLeaf(leaf.len, leaf.wid, col, vein = !shadowOnly && leaf.tier >= 1)
            }
        }
        if (!shadowOnly) {
            val blossom = biome.mid.blossom.copy(alpha = 0.85f)
            drawCircle(blossom, 3.4f, Offset(46f, -12f))
            drawCircle(blossom, 2.6f, Offset(64f, 14f))
        }
    }
}

private fun DrawScope.drawAlmondLeaf(len: Float, wid: Float, color: Color, vein: Boolean) {
    val path = Path().apply {
        moveTo(0f, 0f)
        quadraticTo(len * 0.48f, -wid, len, 0f)
        quadraticTo(len * 0.48f, wid, 0f, 0f)
        close()
    }
    drawPath(path, color)
    if (vein) {
        drawLine(Color.White.copy(alpha = 0.16f), Offset(len * 0.14f, 0f), Offset(len * 0.80f, 0f), 0.85f)
    }
}

private data class SprayLeaf(val x: Float, val y: Float, val deg: Float, val len: Float, val wid: Float, val tier: Int)

private val SPRAY_LEAVES = listOf(
    SprayLeaf(10f, -2f, -54f, 34f, 14f, 0),
    SprayLeaf(14f, 4f, 50f, 32f, 13f, 0),
    SprayLeaf(34f, -5f, -45f, 36f, 14f, 0),
    SprayLeaf(36f, 4f, 44f, 34f, 13f, 0),
    SprayLeaf(24f, -2f, -33f, 32f, 12.5f, 1),
    SprayLeaf(26f, 3f, 32f, 30f, 12f, 1),
    SprayLeaf(52f, -3f, -39f, 32f, 12f, 1),
    SprayLeaf(54f, 4f, 38f, 30f, 11.5f, 1),
    SprayLeaf(68f, 0f, -26f, 28f, 10.5f, 2),
    SprayLeaf(70f, 4f, 28f, 26f, 10f, 2),
    SprayLeaf(82f, 5f, 3f, 28f, 10.5f, 3)
)
