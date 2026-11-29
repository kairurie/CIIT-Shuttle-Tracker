package ph.edu.ciit.shuttletracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.ContentScale
import ph.edu.ciit.shuttletracker.R
import ph.edu.ciit.shuttletracker.ui.figma.FigmaImage

/** The two-towers pin logo (pin only, transparent). Aspect 444:640. */
@Composable
fun PinLogo(x: Float, y: Float, w: Float, offsetY: Float = 0f, alpha: Float = 1f) {
    FigmaImage(R.drawable.logo_pin, x, y + offsetY, w, w * 640f / 444f,
        contentScale = ContentScale.Fit, alpha = alpha, contentDescription = "CIIT Shuttle Tracker logo")
}
