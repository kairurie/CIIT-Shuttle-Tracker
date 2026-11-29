package ph.edu.ciit.shuttletracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** Colours taken straight from the Figma file. */
object Brand {
    val Navy = Color(0xFF04344D)
    val Cyan = Color(0xFF45C8F4)
    val Blue = Color(0xFF3F6FD6)
    val Teal = Color(0xFF2EC4C9)
    val Pink = Color(0xFFE8508A)
    val Yellow = Color(0xFFF6C445)
    val Orange = Color(0xFFF59A3B)
    val White = Color(0xFFFFFFFF)

    val PageBg = Color(0xFFF3F7FA)
    val MutedOnNavy = Color(0xFFB4D7E6)
    val SheetHandle = Color(0xFFC8D6DE)

    // Map
    val MapBg = Color(0xFFEAF1F4)
    val MapBlock = Color(0xFFDCE7EC)
    val MapPark = Color(0xFFD7E6DF)
    val MapRoof = Color(0xFFD2DFE5)
    val MapLabel = Color(0xFF8AA0AB)
    val MapTreeCanopy = Color(0xFFC5DFCF)
    val MapTree = Color(0xFF7FB394)
}

/**
 * The Figma file uses Inter. To get exact typography: download Inter (Google Fonts), put the .ttf files
 * in app/src/main/res/font/ (inter_regular.ttf, inter_medium.ttf, inter_semibold.ttf, inter_bold.ttf)
 * and replace the line below with:
 *
 *   val AppFont = FontFamily(
 *       Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium),
 *       Font(R.font.inter_semibold, FontWeight.SemiBold), Font(R.font.inter_bold, FontWeight.Bold))
 */
val AppFont: FontFamily = FontFamily.Default

@Composable
fun ShuttleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Brand.Navy,
            onPrimary = Brand.White,
            secondary = Brand.Cyan,
            background = Brand.PageBg,
            surface = Brand.White,
        ),
        content = content,
    )
}
