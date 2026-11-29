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

/** Frame "12 · Shuttle not running". Tapping the yellow "Next trip" card starts the demo shuttle. */
@Composable
fun NotRunningScreen(onBack: () -> Unit, onViewSchedule: () -> Unit, onDemoStart: () -> Unit) {
    val e = rememberEnter(520)
    val sheet = Modifier.slideY(e, 461f)

    FigmaScreen(background = Brand.MapBg) {
        StudentMap(0f, 0.3f)
        FigmaBox(0f, 0f, 390f, 383f, Brand.PageBg, alpha = 0.4f)
        TowerLabels(0f)
        RecenterButton(0f)
        FigmaCircle(
            16f, 32f, 44f, Brand.White, shadow = 6f,
            modifier = Modifier.pressable(16f, 32f, 44f, 44f, onClick = onBack),
        )
        FigmaText("‹", 16f, 33f, 30f, Brand.Navy, w = 44f, h = 34f, align = TextAlign.Center)

        FigmaBox(0f, 383f, 390f, 461f, Brand.White, radius = 24f, shadow = 12f, modifier = sheet)
        FigmaBox(171f, 394f, 48f, 5f, Brand.SheetHandle, radius = 3f, modifier = sheet)
        FigmaText(
            "No shuttle running\nright now", 24f, 449f, 26f, Brand.Navy, FontWeight.Bold,
            w = 342f, h = 62f, align = TextAlign.Center, lineHeight = 31f, modifier = sheet,
        )
        FigmaBox(
            40f, 548f, 310f, 116f, SC.Yellow, radius = 28f,
            modifier = sheet.pressable(40f, 548f, 310f, 116f, onClick = onDemoStart),
        )
        FigmaText("Next trip at", 60f, 571f, 14f, Brand.Navy, FontWeight.Medium, w = 270f, modifier = sheet)
        FigmaText("11:45 AM", 60f, 596f, 34f, Brand.Navy, FontWeight.Bold, w = 270f, modifier = sheet)
        FigmaText(
            "ST-01 · Campus Loop · 16 seats", 24f, 690f, 12f, SC.Muted, FontWeight.Medium,
            w = 342f, align = TextAlign.Center, modifier = sheet,
        )
        SButton("View schedule", 24f, 739f, 342f, 52f, onViewSchedule, modifier = sheet)
    }
}
