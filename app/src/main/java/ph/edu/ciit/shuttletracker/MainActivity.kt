package ph.edu.ciit.shuttletracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ph.edu.ciit.shuttletracker.nav.AppNav
import ph.edu.ciit.shuttletracker.ui.theme.ShuttleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ShuttleTheme { AppNav() } }
    }
}
