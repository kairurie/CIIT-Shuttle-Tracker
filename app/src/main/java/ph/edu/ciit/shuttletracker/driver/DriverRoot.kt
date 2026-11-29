package ph.edu.ciit.shuttletracker.driver

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import ph.edu.ciit.shuttletracker.BuildConfig
import ph.edu.ciit.shuttletracker.ShuttleApp
import ph.edu.ciit.shuttletracker.domain.Account
import ph.edu.ciit.shuttletracker.domain.EventTarget
import ph.edu.ciit.shuttletracker.domain.EventType
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.screens.account.AccountScreen
import ph.edu.ciit.shuttletracker.ui.components.CampusMap
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.theme.Brand

private enum class Phase { READY, ACTIVE, ARRIVED }

/**
 * Driver panel. Phases map onto the three existing screens:
 * OFFLINE -> READY, AT_TOWER -> ARRIVED (dwell / boarding, any tower), EN_ROUTE -> ACTIVE.
 * Overlays: edit departure, notify students, today's schedule, today's trips, go-offline confirmation, menu.
 */
@Composable
fun DriverRoot(account: Account, onSignOut: () -> Unit, onReEnroll: () -> Unit) {
    val ctx = LocalContext.current
    val graph = (ctx.applicationContext as ShuttleApp).graph
    val vm: DriverViewModel = viewModel(key = "driver_${System.identityHashCode(graph.driver)}")
    val u by vm.ui.collectAsStateWithLifecycle()
    val s = u.s

    var showEdit by remember { mutableStateOf(false) }
    var showNotify by remember { mutableStateOf(false) }
    var showSchedule by rememberSaveable { mutableStateOf(false) }
    var showTrips by rememberSaveable { mutableStateOf(false) }
    var showAccount by rememberSaveable { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var banner by remember { mutableStateOf<String?>(null) }
    var keepOn by remember { mutableStateOf(vm.prefs.keepScreenOn) }
    var autoDepart by remember { mutableStateOf(vm.prefs.autoDepart) }
    var picked by rememberSaveable { mutableStateOf<Tower?>(null) }
    var permAsked by rememberSaveable { mutableStateOf(false) }
    var batteryHint by remember { mutableStateOf(!vm.prefs.batteryHintShown) }
    val selected = picked ?: s.detectedTower ?: Tower.INTERWEAVE
    val haptics = LocalHapticFeedback.current

    // permissions: location (GPS) + notifications (Android 13+)
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.setVisible(true); vm.syncService() }
    LaunchedEffect(Unit) {
        if (!permAsked) {
            permAsked = true
            val list = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
            perms.launch(list.toTypedArray())
        }
    }

    // low-power preview GPS only while the screen is visible
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) { vm.setVisible(true); vm.syncService() }
            if (e == Lifecycle.Event.ON_STOP) vm.setVisible(false)
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs); vm.setVisible(false) }
    }
    // a restored trip (app killed mid-trip) restarts the location service
    LaunchedEffect(s.online) { vm.syncService() }

    // keep the screen on while online (driver toggle)
    val view = LocalView.current
    DisposableEffect(keepOn, s.online) {
        view.keepScreenOn = keepOn && s.online
        onDispose { view.keepScreenOn = false }
    }

    // alerts: new student at the other tower (vibrate + sound + banner), trip summary, info
    LaunchedEffect(vm) {
        vm.alerts.collect { a ->
            when (a) {
                is DriverAlert.NewWaiting -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val text = "${a.count} ${if (a.count == 1) "student" else "students"} waiting at ${a.tower.label}"
                    banner = text
                    graph.notifier.alert("Student waiting", text) // sound + vibration per channel settings
                }
                is DriverAlert.TripDone -> toast = a.text
                is DriverAlert.Info -> toast = a.text
            }
        }
    }
    LaunchedEffect(banner) { if (banner != null) { delay(6_000); banner = null } }
    LaunchedEffect(toast) { if (toast != null) { delay(3_200); toast = null } }

    val phase = when (s.status) {
        ShuttleStatus.OFFLINE -> Phase.READY
        ShuttleStatus.EN_ROUTE -> Phase.ACTIVE
        ShuttleStatus.AT_TOWER -> Phase.ARRIVED
    }
    val needLocation = { !graph.location.hasPermission() }
    val actions = DriverActions(
        onPower = {
            if (s.online) showEnd = true
            else if (needLocation()) toast = "Allow location first (Settings → Apps → CIIT Shuttle → Location)"
            else vm.goOnline(selected)
        },
        onNotify = { showNotify = true },
        onEdit = { showEdit = true },
        onSchedule = { showSchedule = true },
        onProfile = { showMenu = true },
        onTrips = { showTrips = true },
        onStartTrip = { vm.startTrip() },
        onArrivedManual = { vm.session?.markArrived() },
        onSeats = { vm.seats(it) },
        onUndoSeats = { vm.undoSeats() },
        onPickTower = { picked = it },
    )
    val nextFrom = s.tower ?: selected
    val nextDep = ScheduleEngine.nextDeparture(u.schedule, nextFrom.other, u.now)
    val messages = listOf(
        QuickMessage(EventType.MESSAGE, "I'm on my way"),
        QuickMessage(EventType.MESSAGE, "Arriving in 3 min"),
        QuickMessage(EventType.DELAYED, "Delayed 5 min"),
        QuickMessage(EventType.VAN_FULL, "Van is full" + (nextDep?.let { ", next trip ${ScheduleEngine.formatTime(it)}" } ?: "")),
    )
    val defaultTarget = when {
        s.status == ShuttleStatus.EN_ROUTE && s.toTower != null -> EventTarget.of(s.toTower)
        s.tower != null && u.queue.at(s.tower.other).total > 0 -> EventTarget.of(s.tower.other)
        u.queue.glitch.total >= u.queue.interweave.total -> EventTarget.GLITCH
        else -> EventTarget.INTERWEAVE
    }

    Box(Modifier.fillMaxSize()) {
        FigmaScreen(background = Brand.PageBg, topInsetColor = Brand.Navy) {
            CampusMap(
                from = s.tower ?: Tower.INTERWEAVE,
                shuttleProgress = when (phase) { Phase.READY -> null; Phase.ACTIVE -> s.progress.toFloat(); Phase.ARRIVED -> 1f },
                shuttlePos = s.lastFix?.p,
            )
            Crossfade(targetState = phase, modifier = Modifier.fillMaxSize(), animationSpec = tween(350), label = "driverPhase") { p ->
                when (p) {
                    Phase.READY -> DriverReadyScreen(u, selected, actions)
                    Phase.ACTIVE -> DriverActiveScreen(u, actions)
                    Phase.ARRIVED -> DriverArrivedScreen(u, actions)
                }
            }
            val err = s.error
            TopBanner(banner != null || err != null, banner ?: err ?: "", bg = if (banner != null) Brand.Yellow else Brand.Pink,
                fg = if (banner != null) Brand.Navy else Brand.White)
            if (batteryHint && s.online) {
                TopBanner(true, "Tip: allow the app to run in background (tap)", bg = Brand.Cyan)
                ph.edu.ciit.shuttletracker.ui.figma.FigmaBox(16f, 136f, 358f, 52f, onClick = {
                    batteryHint = false; vm.prefs.batteryHintShown = true
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }, label = "Open battery settings") {}
            }
            SentToast(visible = toast != null, text = toast ?: "")
            NotifySheet(
                visible = showNotify, queue = u.queue, defaultTarget = defaultTarget, messages = messages,
                onClose = { showNotify = false },
                onSend = { m, target ->
                    if (vm.send(m.type, m.text, target)) {
                        val n = when (target) { EventTarget.ALL -> u.queue.total; EventTarget.INTERWEAVE -> u.queue.interweave.total; EventTarget.GLITCH -> u.queue.glitch.total }
                        toast = "Sent to $n ${if (n == 1) "student" else "students"}"
                    }
                    showNotify = false
                },
            )
            EditDepartureSheet(
                visible = showEdit, tower = if (s.status == ShuttleStatus.AT_TOWER) s.tower else null,
                scheduledMs = s.scheduledDepartureMs, expectedMs = s.expectedDepartureMs,
                nextAfterScheduledMs = s.tower?.let { t -> s.scheduledDepartureMs?.let { ScheduleEngine.departureAfter(u.schedule, t, it) } },
                now = u.now, onClose = { showEdit = false },
                onSave = { vm.setDeparture(it); showEdit = false; toast = "Departure set to ${ScheduleEngine.formatTime(it)}" },
                onClearOverride = { vm.clearOverride(); showEdit = false },
                onSkip = { vm.skipTrip(); showEdit = false },
            )
            DriverScheduleScreen(visible = showSchedule, schedule = u.schedule, now = u.now, trips = u.trips,
                onBack = { showSchedule = false }, onProfile = { showMenu = true })
            TripsScreen(visible = showTrips, counters = u.counters, trips = u.trips, onBack = { showTrips = false }, onProfile = { showMenu = true })
            EndTripDialog(
                visible = showEnd, onCancel = { showEnd = false },
                onConfirm = { showEnd = false; vm.goOffline() },
                title = if (s.status == ShuttleStatus.EN_ROUTE) "End trip?" else "Go offline?",
                body = if (s.status == ShuttleStatus.EN_ROUTE) "This trip is logged as incomplete and not counted. Location sharing stops; students see \"No shuttle running\"."
                else "Location sharing stops and students see \"No shuttle running\". The queue stays as it is.",
            )
            val lastSync = s.lastSyncMs?.let { "Last sync ${((System.currentTimeMillis() - it) / 1000)} s ago" } ?: "Not synced yet"
            val items = buildList {
                add(MenuItem("Today's trips") { showMenu = false; showTrips = true })
                add(MenuItem("Account & security") { showMenu = false; showAccount = true })
                add(MenuItem("Keep screen on: ${if (keepOn) "On" else "Off"}") { keepOn = !keepOn; vm.prefs.keepScreenOn = keepOn })
                add(MenuItem("Auto-detect departure: ${if (autoDepart) "On" else "Off"}") { autoDepart = !autoDepart; vm.prefs.autoDepart = autoDepart })
                add(MenuItem("Battery & background") {
                    showMenu = false
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) }
                })
                if (BuildConfig.DEBUG) add(MenuItem(if (s.recordingRoute) "Stop recording route (${vm.session?.breadcrumbs?.size ?: 0})" else "Record route (debug)") { vm.toggleRecording() })
            }
            ProfileMenu(visible = showMenu, email = account.email, lastSync = lastSync, items = items,
                onDismiss = { showMenu = false }, onSignOut = { showMenu = false; onSignOut() })
        }
        if (showAccount) AccountScreen(account, onBack = { showAccount = false }, onReEnroll = { showAccount = false; onReEnroll() }, onSignOut = onSignOut)
    }
}
