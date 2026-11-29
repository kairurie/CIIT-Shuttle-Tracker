package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable

/** Frame "02 · Already here hint": the panel with the yellow "pick the other tower" hint. */
@Composable
fun AlreadyHereScreen(onInterweave: () -> Unit, onGlitch: () -> Unit, onGlitchLong: () -> Unit, onSignOut: () -> Unit) =
    StudentPanelContent(PanelMode.Hint, onInterweave, onGlitch, onGlitchLong, onSignOut)
