package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable

/** Frame "20 · Location skipped": the panel with the "Location off" warning. */
@Composable
fun LocationSkippedScreen(onInterweave: () -> Unit, onGlitch: () -> Unit, onGlitchLong: () -> Unit, onSignOut: () -> Unit) =
    StudentPanelContent(PanelMode.Skipped, onInterweave, onGlitch, onGlitchLong, onSignOut)
