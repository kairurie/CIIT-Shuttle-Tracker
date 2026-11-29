package ph.edu.ciit.shuttletracker.driver

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import ph.edu.ciit.shuttletracker.data.ScheduleData
import ph.edu.ciit.shuttletracker.data.ShuttleSim
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.components.CampusMap
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.theme.Brand

private enum class Phase { READY, ACTIVE, ARRIVED }

/**
 * Driver panel. Internal state machine over the 10 Figma frames:
 * READY (01, 08 when sent) -> ACTIVE (02) -> ARRIVED (03/04/05) -> ACTIVE ... ; overlays: edit departure (06),
 * notify students (07), today's schedule (09), end trip confirmation (10).
 */
@Composable
fun DriverRoot(onSignOut: () -> Unit) {
    val sim by ShuttleSim.state.collectAsState()

    var dir by remember { mutableStateOf(Tower.GLITCH) }      // direction of the next trip
    var showEdit by remember { mutableStateOf(false) }
    var showNotify by remember { mutableStateOf(false) }
    var showSchedule by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var boarded by remember { mutableStateOf(11) }
    var boardSecs by remember { mutableStateOf(300) }
    var sendTick by remember { mutableStateOf(0) }
    var resend by remember { mutableStateOf(0) }
    var toast by remember { mutableStateOf(false) }
    var toastText by remember { mutableStateOf("") }

    val phase = when {
        !sim.active -> Phase.READY
        sim.tripRunning -> Phase.ACTIVE
        else -> Phase.ARRIVED
    }

    LaunchedEffect(Unit) { if (sim.departureLabel == "10:00 AM") ShuttleSim.setDeparture("11:45 AM") }
    LaunchedEffect(phase) {
        if (phase == Phase.ARRIVED) {
            boarded = 11
            boardSecs = 300
            while (boardSecs > 0) { delay(1000); boardSecs -= 1 }
        }
    }
    LaunchedEffect(sendTick) {
        if (sendTick > 0) {
            resend = 60
            toast = true
            delay(2400)
            toast = false
        }
    }
    LaunchedEffect(sendTick) {
        if (sendTick > 0) {
            while (resend > 0) { delay(1000); resend -= 1 }
        }
    }

    val seatsFree = (sim.capacity - sim.seatsTaken).coerceAtLeast(0)
    val waitFrom = sim.queued
    val waitInterweave = if (sim.from == Tower.INTERWEAVE) waitFrom else 12
    val waitGlitch = if (sim.from == Tower.GLITCH) waitFrom else 12
    val sentLocked = resend > 0
    val notifyLabel = if (sentLocked) "Sent, resend in ${ScheduleData.formatEta(resend)}" else "Notify Students: I'm on my way"
    val openNotify = { showNotify = true }
    val openEdit = { showEdit = true }
    val openSchedule = { showSchedule = true }
    val openMenu = { showMenu = true }

    FigmaScreen(background = Brand.PageBg) {
        CampusMap(
            from = sim.from,
            shuttleProgress = when (phase) {
                Phase.READY -> null
                Phase.ACTIVE -> sim.progress
                Phase.ARRIVED -> 1f
            },
        )

        Crossfade(targetState = phase, modifier = Modifier.fillMaxSize(), animationSpec = tween(350), label = "driverPhase") { p ->
            when (p) {
                Phase.READY -> DriverReadyScreen(
                    departure = sim.departureLabel, from = dir,
                    waitInterweave = waitInterweave, waitGlitch = waitGlitch, seatsLeft = seatsFree,
                    notifyLabel = notifyLabel, notifyEnabled = !sentLocked, onNotify = openNotify,
                    onPower = { ShuttleSim.setActive(true); ShuttleSim.startTrip(dir) },
                    onEdit = openEdit, onSchedule = openSchedule, onProfile = openMenu,
                )
                Phase.ACTIVE -> DriverActiveScreen(
                    to = sim.to, from = sim.from, etaSeconds = sim.etaSeconds,
                    waitInterweave = waitInterweave, waitGlitch = waitGlitch, seatsLeft = seatsFree,
                    notifyLabel = notifyLabel, notifyEnabled = !sentLocked, onNotify = openNotify,
                    onPower = { showEnd = true },
                    onEdit = openEdit, onSchedule = openSchedule, onProfile = openMenu,
                )
                Phase.ARRIVED -> DriverArrivedScreen(
                    at = sim.to, next = sim.from, boarded = boarded, capacity = sim.capacity, boardSeconds = boardSecs,
                    waitInterweave = waitInterweave, waitGlitch = waitGlitch,
                    onMinus = { boarded = (boarded - 1).coerceAtLeast(0) },
                    onPlus = { boarded = (boarded + 1).coerceAtMost(sim.capacity) },
                    onStartTrip = { ShuttleSim.startTrip(sim.to) },
                    onPower = { showEnd = true },
                    onEdit = openEdit, onSchedule = openSchedule, onProfile = openMenu,
                )
            }
        }

        SentToast(visible = toast, text = toastText)
        NotifySheet(
            visible = showNotify, queued = sim.queued,
            onClose = { showNotify = false },
            onSend = {
                toastText = "Sent to ${sim.queued} students"
                ShuttleSim.notifyStudents()
                showNotify = false
                sendTick += 1
            },
        )
        EditDepartureSheet(
            visible = showEdit, label = sim.departureLabel, direction = dir,
            onClose = { showEdit = false },
            onSave = { label, d ->
                ShuttleSim.setDeparture(label)
                dir = d
                showEdit = false
            },
        )
        DriverScheduleScreen(visible = showSchedule, onBack = { showSchedule = false }, onProfile = openMenu)
        EndTripDialog(
            visible = showEnd, onCancel = { showEnd = false },
            onConfirm = { showEnd = false; ShuttleSim.endTrip() },
        )
        ProfileMenu(visible = showMenu, onDismiss = { showMenu = false }, onSignOut = { showMenu = false; onSignOut() })
    }
}
