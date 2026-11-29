package ph.edu.ciit.shuttletracker.driver

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.fdp
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Tower name pills and the locate button that float over the map (all frames with a map). */
@Composable
internal fun MapOverlay() {
    if (ph.edu.ciit.shuttletracker.BuildConfig.USE_GOOGLE_MAPS || ph.edu.ciit.shuttletracker.BuildConfig.USE_OSM_MAPS) return
    FigmaBox(17f, 240f, 106f, 26f, Color.White, 10f, shadow = 4f)
    FigmaText("Interweave", 17f, 247f, 11f, Brand.Navy, FontWeight.Bold, w = 106f, align = TextAlign.Center)
    FigmaBox(202f, 421f, 100f, 26f, Color.White, 10f, shadow = 4f)
    FigmaText("Glitch Tower", 202f, 428f, 11f, Brand.Navy, FontWeight.Bold, w = 100f, align = TextAlign.Center)
    FigmaCircle(
        319f, 391f, 48f, Color.White, shadow = 6f,
        modifier = Modifier.pressScale(onClick = {}),
    ) {
        Icon(Icons.Filled.MyLocation, contentDescription = "Locate", tint = Brand.Navy, modifier = Modifier.size(fdp(22f)))
    }
}
