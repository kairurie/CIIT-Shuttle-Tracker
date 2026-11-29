package ph.edu.ciit.shuttletracker.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import ph.edu.ciit.shuttletracker.BuildConfig
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerGeo
import ph.edu.ciit.shuttletracker.ui.figma.DESIGN_H
import ph.edu.ciit.shuttletracker.ui.figma.DESIGN_W
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Fixed positions (design units, 390x844) of the two towers and the road between them. */
object MapGeometry {
    val interweave = Offset(95f, 250f)
    val glitch = Offset(300f, 470f)
    private val bend = Offset(95f, 470f) // road goes down, then right
    val route = listOf(interweave, bend, glitch)

    fun pointOn(t: Float, reversed: Boolean = false): Offset {
        val tt = (if (reversed) 1f - t else t).coerceIn(0f, 1f)
        val l1 = (bend - interweave).getDistance()
        val l2 = (glitch - bend).getDistance()
        val d = tt * (l1 + l2)
        return if (d <= l1) interweave + (bend - interweave) * (d / l1)
        else bend + (glitch - bend) * ((d - l1) / l2)
    }
    fun towerPos(t: Tower) = if (t == Tower.INTERWEAVE) interweave else glitch
}

/**
 * Stylised campus map drawn full-screen on the design canvas (one layer, no nesting).
 * [shuttleProgress] (0..1 from [from] to its other tower) draws the moving shuttle marker when not null.
 * [showYou] draws the pulsing blue "you are here" dot at [youAt].
 */
@Composable
fun CampusMap(
    modifier: Modifier = Modifier,
    from: Tower = Tower.INTERWEAVE,
    shuttleProgress: Float? = null,
    showRoute: Boolean = true,
    youAt: Offset? = null,
    mapHeight: Float = DESIGN_H,
    /** Live GPS of the shuttle as published by the driver (real maps use it; the drawn map uses progress). */
    shuttlePos: TowerGeo.P? = null,
) {
    if (BuildConfig.USE_GOOGLE_MAPS) {
        GoogleCampusMap(modifier, from, shuttleProgress, mapHeight, shuttlePos)
        return
    }
    if (BuildConfig.USE_OSM_MAPS) {
        OsmCampusMap(modifier, from, shuttleProgress, mapHeight, shuttlePos)
        return
    }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val ring by pulse.animateFloat(
        1f, 1.32f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "ring")
    val ringA by pulse.animateFloat(
        0.18f, 0.05f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "ringA")

    Canvas(modifier.figma(0f, 0f, DESIGN_W, mapHeight)) {
        val k = size.width / DESIGN_W
        fun p(o: Offset) = Offset(o.x * k, o.y * k)
        drawRect(Brand.MapBg, size = size)
        // city blocks
        val blocks = listOf(
            Rect4(0f, 90f, 70f, 130f), Rect4(130f, 60f, 120f, 150f), Rect4(280f, 90f, 110f, 110f),
            Rect4(0f, 300f, 60f, 130f), Rect4(140f, 290f, 90f, 150f), Rect4(270f, 280f, 120f, 150f),
            Rect4(0f, 520f, 120f, 160f), Rect4(160f, 520f, 90f, 120f), Rect4(290f, 540f, 100f, 200f),
        )
        blocks.forEachIndexed { i, b ->
            drawRoundRect(if (i == 4) Brand.MapPark else Brand.MapBlock, p(Offset(b.x, b.y)),
                Size(b.w * k, b.h * k), androidx.compose.ui.geometry.CornerRadius(10f * k))
        }
        listOf(Offset(160f, 320f), Offset(190f, 350f), Offset(210f, 310f)).forEach {
            drawCircle(Brand.MapTreeCanopy, 14f * k, p(it)); drawCircle(Brand.MapTree, 5f * k, p(it))
        }
        if (showRoute) {
            val path = androidx.compose.ui.graphics.Path().apply {
                MapGeometry.route.forEachIndexed { i, o -> if (i == 0) moveTo(p(o).x, p(o).y) else lineTo(p(o).x, p(o).y) }
            }
            drawPath(path, Color.White, style = Stroke(16f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, Brand.Cyan, style = Stroke(6f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        // tower pins
        pin(this, p(MapGeometry.interweave), k, Brand.Pink)
        pin(this, p(MapGeometry.glitch), k, Brand.Blue)
        if (shuttleProgress != null) {
            val pos = p(MapGeometry.pointOn(shuttleProgress, reversed = from == Tower.GLITCH))
            drawCircle(Brand.Navy.copy(alpha = 0.18f), 20f * k, pos)
            drawCircle(Brand.Navy, 14f * k, pos)
            drawCircle(Color.White, 14f * k, pos, style = Stroke(3f * k))
            drawCircle(Brand.Cyan, 5f * k, pos)
        }
        if (youAt != null) {
            val c = p(youAt)
            drawCircle(Brand.Blue.copy(alpha = ringA), 26f * k * ring, c)
            drawCircle(Color.White, 11f * k, c)
            drawCircle(Brand.Blue, 8f * k, c)
        }
    }
}

private data class Rect4(val x: Float, val y: Float, val w: Float, val h: Float)

private fun pin(d: DrawScope, at: Offset, k: Float, color: Color) = with(d) {
    drawCircle(Brand.Navy.copy(alpha = 0.15f), 10f * k, at)
    drawCircle(color, 12f * k, Offset(at.x, at.y - 18f * k))
    drawCircle(Color.White, 5f * k, Offset(at.x, at.y - 18f * k))
}
