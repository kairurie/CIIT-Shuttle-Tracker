package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame "19 · Today's schedule". Rows slide up one after another. */
@Composable
fun ScheduleScreen(onBack: () -> Unit) {
    val head = rememberEnter(450)
    val guide = Modifier.slideY(rememberEnter(450, 100), 24f, fade = true)
    val rows = listOf(
        Triple("11:45 AM", "Interweave Tower → Glitch Tower", 364f),
        Triple("12:00 PM", "Glitch Tower → Interweave Tower", 476f),
        Triple("12:15 PM", "Interweave Tower → Glitch Tower", 588f),
    )
    val r0 = Modifier.slideY(rememberEnter(450, 180), 24f, fade = true)
    val r1 = Modifier.slideY(rememberEnter(450, 260), 24f, fade = true)
    val r2 = Modifier.slideY(rememberEnter(450, 340), 24f, fade = true)
    val mods = listOf(r0, r1, r2)
    val foot = Modifier.slideY(rememberEnter(450, 420), 24f, fade = true)

    FigmaScreen(background = Brand.PageBg) {
        FigmaBox(0f, 0f, 390f, 216f, Brand.Navy)
        DimmedGlitch(150f, 30f, 240f, 73f)
        FigmaCircle(
            16f, 32f, 44f, Brand.White, shadow = 6f,
            modifier = Modifier.pressable(16f, 32f, 44f, 44f, onClick = onBack),
        )
        FigmaText("‹", 16f, 33f, 30f, Brand.Navy, w = 44f, h = 34f, align = TextAlign.Center)
        FigmaText("Today's schedule", 24f, 117f, 28f, Brand.White, FontWeight.Bold, w = 342f, h = 33f, modifier = Modifier.slideY(head, 12f, fade = true))
        FigmaText("Campus Loop · ST-01 · 16 seats", 24f, 159f, 13f, SC.OnNavy, w = 342f, modifier = Modifier.slideY(head, 12f, fade = true))

        FigmaBox(24f, 241f, 342f, 94f, SC.Yellow, radius = 24f, modifier = guide)
        FigmaText("The printed schedule is only a guide.", 40f, 258f, 13f, Brand.Navy, FontWeight.Bold, w = 310f, modifier = guide)
        FigmaText(
            "ETA comes from the driver's live GPS.\nIt is the same number the driver sees.",
            40f, 284f, 12f, Brand.Navy, w = 310f, h = 30f, lineHeight = 15f, modifier = guide,
        )

        rows.forEachIndexed { i, (time, dir, y) ->
            FigmaBox(24f, y, 342f, 92f, Brand.White, radius = 24f, shadow = 2f, modifier = mods[i])
            FigmaText(time, 40f, y + 15f, 22f, Brand.Navy, FontWeight.Bold, w = 200f, modifier = mods[i])
            FigmaText(dir, 40f, y + 52f, 12f, SC.Muted, w = 310f, modifier = mods[i])
        }

        FigmaText(
            "Example schedule · Times may change", 24f, 706f, 11f, SC.Muted, FontWeight.Medium,
            w = 342f, align = TextAlign.Center, modifier = foot,
        )
        SButton("Back to map", 24f, 755f, 342f, 52f, onBack, modifier = foot)
    }
}
