package ph.edu.ciit.shuttletracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.theme.Brand

private val weave = listOf(Brand.Orange, Brand.Pink, Brand.Yellow, Brand.Teal, Brand.Blue)

/** Interweave tower texture: woven chevron bands. */
@Composable
fun InterweaveBand(x: Float, y: Float, w: Float, h: Float, alpha: Float = 1f) {
    Canvas(Modifier.figma(x, y, w, h)) {
        val k = size.width / w
        drawRect(Brand.Navy, size = size)
        val bandH = 22f * k
        var i = -3
        while (i * bandH < size.height + 80 * k) {
            val yy = i * bandH
            val path = Path().apply {
                moveTo(-10f, yy); lineTo(size.width / 2, yy + 36f * k); lineTo(size.width + 10f, yy)
            }
            drawPath(path, weave[((i % 5) + 5) % 5].copy(alpha = alpha), style = Stroke(24f * k))
            i++
        }
    }
}

/** Glitch tower texture: vertical slats with displaced slices and colour blocks. */
@Composable
fun GlitchTexture(x: Float, y: Float, w: Float, h: Float) {
    Canvas(Modifier.figma(x, y, w, h)) {
        val k = size.width / w
        drawRect(Color(0xFF14587A), size = size)
        val cols = listOf(Color(0xFF45C8F4), Color(0xFF2B7FA6), Color(0xFFBFEAFB))
        val blocks = listOf(Brand.Pink, Brand.Teal, Brand.Yellow, Brand.Orange)
        var yy = 0f; var idx = 0
        while (yy < size.height) {
            val sh = ((idx * 37) % 24 - 12) * k
            val sliceH = (28f + (idx * 13) % 30) * k
            var xx = -20f * k
            var n = 0
            while (xx < size.width + 20 * k) {
                drawRect(cols[n % 3], Offset(xx + sh, yy), Size((if (n % 3 == 0) 5f else 3f) * k, sliceH)); xx += 8f * k; n++
            }
            drawRect(blocks[idx % 4], Offset(((idx * 61) % (w.toInt().coerceAtLeast(1))) * k, yy + sliceH * 0.4f), Size(46f * k, 9f * k))
            yy += sliceH; idx++
        }
    }
}

/** Navy header block (0..[h]) with the dimmed glitch texture on the right, used by full-screen pages. */
@Composable
fun DimmedGlitchHeader(h: Float = 176f) {
    Canvas(Modifier.figma(0f, 0f, 390f, h)) { drawRect(Brand.Navy, size = size) }
    GlitchTexture(150f, 30f, 240f, 73f)
    Canvas(Modifier.figma(150f, 30f, 240f, 73f)) {
        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Brand.Navy, Brand.Navy.copy(alpha = 0.5f))), size = size)
    }
}
