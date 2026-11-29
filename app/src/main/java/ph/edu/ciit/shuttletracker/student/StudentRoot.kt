package ph.edu.ciit.shuttletracker.student

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import ph.edu.ciit.shuttletracker.data.CloudSync
import ph.edu.ciit.shuttletracker.data.ShuttleSim
import ph.edu.ciit.shuttletracker.data.Tower

private enum class S {
    ALLOW, PANEL, SKIPPED, ALREADY_HERE, WAITING, NOTIFIED, ARRIVING, ON_BOARD, ARRIVED,
    NOT_RUNNING, FULL, DELAY, SCHEDULE
}

/** Student flow: one state machine over all 13 Figma frames. */
@Composable
fun StudentRoot(onSignOut: () -> Unit, onRequestLocation: () -> Unit = {}) {
    var s by remember { mutableStateOf(S.ALLOW) }
    var waitSec by remember { mutableIntStateOf(360) }
    val sim by ShuttleSim.state.collectAsState()

    // waiting countdown (demo speed) while in a waiting-type screen
    LaunchedEffect(s) {
        if (!CloudSync.cloud && s in listOf(S.WAITING, S.NOTIFIED, S.ARRIVING, S.FULL, S.DELAY)) {
            while (waitSec > 0) {
                delay(1000); waitSec -= 1
                if (waitSec <= 60 && (s == S.WAITING || s == S.NOTIFIED)) s = S.ARRIVING
            }
        }
    }
    // live mode: the wait time follows the real shuttle published by the driver's phone
    LaunchedEffect(sim.etaSeconds, sim.to, sim.tripRunning) {
        if (CloudSync.cloud && s in listOf(S.WAITING, S.NOTIFIED, S.ARRIVING, S.FULL, S.DELAY)) {
            waitSec = if (!sim.tripRunning) 360 else if (sim.to == Tower.INTERWEAVE) sim.etaSeconds else sim.etaSeconds + 300
            if (waitSec <= 60 && (s == S.WAITING || s == S.NOTIFIED)) s = S.ARRIVING
        }
    }
    // arrival detected -> "You have arrived"
    LaunchedEffect(sim.arrivedAtDestination) { if (sim.arrivedAtDestination) s = S.ARRIVED }

    fun startWaiting() {
        if (CloudSync.cloud && !sim.active) { s = S.NOT_RUNNING; return } // driver is offline
        waitSec = 360; s = S.WAITING
    }
    val toPanel = { s = S.PANEL }

    Crossfade(s, animationSpec = tween(350), label = "student") { cur ->
        when (cur) {
            S.ALLOW -> AllowLocationScreen(onAllow = { onRequestLocation(); s = S.ALREADY_HERE }, onNotNow = { s = S.SKIPPED })
            S.PANEL -> StudentPanelScreen(onInterweave = { s = S.ALREADY_HERE }, onGlitch = { startWaiting() },
                onGlitchLong = { s = S.NOT_RUNNING }, onSignOut = onSignOut)
            S.SKIPPED -> LocationSkippedScreen(onInterweave = { s = S.ALREADY_HERE }, onGlitch = { startWaiting() },
                onGlitchLong = { s = S.NOT_RUNNING }, onSignOut = onSignOut)
            S.ALREADY_HERE -> AlreadyHereScreen(onInterweave = { s = S.ALREADY_HERE }, onGlitch = { startWaiting() },
                onGlitchLong = { s = S.NOT_RUNNING }, onSignOut = onSignOut)
            S.WAITING -> WaitingScreen(waitSec, true, onBack = toPanel,
                onNotify = { ShuttleSim.studentNotifyDriver(Tower.INTERWEAVE); s = S.NOTIFIED },
                onChange = toPanel, onDemoDelay = { s = S.DELAY }, onDemoFull = { s = S.FULL })
            S.NOTIFIED -> DriverNotifiedScreen(waitSec, false, onBack = toPanel, onChange = toPanel,
                onCancel = { ShuttleSim.studentCancelWaiting(); s = S.WAITING })
            S.ARRIVING -> ShuttleArrivingScreen(waitSec, false, onBack = toPanel, onChange = toPanel,
                onCancel = { ShuttleSim.studentCancelWaiting(); s = S.PANEL },
                onBoardNow = { ShuttleSim.startTrip(Tower.INTERWEAVE); s = S.ON_BOARD })
            S.ON_BOARD -> OnBoardScreen(progress = sim.progress, etaSec = sim.etaSeconds, slideIn = true, onBack = toPanel)
            S.ARRIVED -> ArrivedScreen(left = "Interweave Tower", arrived = "Glitch Tower", rideTime = "1 min",
                onClose = { ShuttleSim.clearArrival(); s = S.PANEL })
            S.NOT_RUNNING -> NotRunningScreen(onBack = toPanel, onViewSchedule = { s = S.SCHEDULE },
                onDemoStart = { startWaiting() })
            S.FULL -> VanFullScreen(waitSec, false, onBack = toPanel, onNotify = { ShuttleSim.studentNotifyDriver(Tower.INTERWEAVE) },
                onChange = toPanel, onClear = { s = S.WAITING })
            S.DELAY -> DelayScreen(waitSec, false, onBack = { s = S.WAITING }, onNotify = { ShuttleSim.studentNotifyDriver(Tower.INTERWEAVE); s = S.NOTIFIED },
                onChange = toPanel, onClear = { s = S.WAITING })
            S.SCHEDULE -> ScheduleScreen(onBack = { s = S.NOT_RUNNING })
        }
    }
}
