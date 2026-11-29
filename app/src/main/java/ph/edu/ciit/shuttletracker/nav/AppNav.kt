package ph.edu.ciit.shuttletracker.nav

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import ph.edu.ciit.shuttletracker.data.AuthRepository
import ph.edu.ciit.shuttletracker.data.CloudSync
import ph.edu.ciit.shuttletracker.data.Role
import ph.edu.ciit.shuttletracker.driver.DriverRoot
import ph.edu.ciit.shuttletracker.screens.loading.LoadingScreen
import ph.edu.ciit.shuttletracker.screens.login.LoginScreen
import ph.edu.ciit.shuttletracker.student.StudentRoot

private enum class Dest { LOADING, LOGIN, STUDENT, DRIVER }

@Composable
fun AppNav() {
    val ctx = LocalContext.current
    var dest by remember { mutableStateOf(Dest.LOADING) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        CloudSync.restartLocation() // start GPS as soon as the person answered
    }
    val requestPerms: () -> Unit = {
        val list = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
        permLauncher.launch(list.toTypedArray())
    }

    // live sync with Firebase only while a panel is open (does nothing if Firebase is not set up)
    LaunchedEffect(dest) {
        when (dest) {
            Dest.STUDENT -> CloudSync.start(ctx, Role.STUDENT)
            Dest.DRIVER -> { CloudSync.start(ctx, Role.DRIVER); requestPerms() }
            else -> CloudSync.stop()
        }
    }

    Crossfade(dest, animationSpec = tween(450), label = "nav") { d ->
        when (d) {
            Dest.LOADING -> LoadingScreen(onFinished = { dest = Dest.LOGIN })
            Dest.LOGIN -> LoginScreen(onLoggedIn = { acc ->
                // role detection: driver account -> driver panel, otherwise student panel
                dest = if (acc.role == Role.DRIVER) Dest.DRIVER else Dest.STUDENT
            })
            Dest.STUDENT -> StudentRoot(onSignOut = { AuthRepository.logout(); dest = Dest.LOGIN }, onRequestLocation = requestPerms)
            Dest.DRIVER -> DriverRoot(onSignOut = { AuthRepository.logout(); dest = Dest.LOGIN })
        }
    }
}
