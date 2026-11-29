package ph.edu.ciit.shuttletracker.student

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import ph.edu.ciit.shuttletracker.ShuttleApp
import ph.edu.ciit.shuttletracker.domain.Account
import ph.edu.ciit.shuttletracker.screens.account.AccountScreen

/**
 * Student flow driven by real state: (allow location) -> pickup detected from GPS or chosen -> live ETA
 * (verdict, notify, class planner) -> on board -> arrived. Works the same in both directions.
 */
@Composable
fun StudentRoot(account: Account, onSignOut: () -> Unit, onReEnroll: () -> Unit) {
    val ctx = LocalContext.current
    val graph = (ctx.applicationContext as ShuttleApp).graph
    val vm: StudentViewModel = viewModel(key = "student_${System.identityHashCode(graph.student)}")
    val u by vm.ui.collectAsStateWithLifecycle()
    val st = u.st

    var choosing by rememberSaveable { mutableStateOf(false) }
    var showSchedule by rememberSaveable { mutableStateOf(false) }
    var showAccount by rememberSaveable { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showEtaInfo by remember { mutableStateOf(false) }
    var locTimedOut by remember { mutableStateOf(false) }
    var permTick by remember { mutableIntStateOf(0) } // re-read permission state after dialogs / settings

    val granted = remember(permTick) { graph.location.hasPermission() }
    val servicesOn = remember(permTick) { graph.location.servicesOn() }
    val asked = remember(permTick) { vm.prefs.locationAsked }
    val activity = ctx as? Activity
    val rationale = remember(permTick) {
        activity?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION) } ?: false
    }

    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.prefs.locationAsked = true; permTick++; vm.setVisible(true)
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val askLocation = {
        locPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    // location only while visible (or while waiting, owned by the session + service)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) { permTick++; vm.setVisible(true) }
            if (e == Lifecycle.Event.ON_STOP) vm.setVisible(false)
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs); vm.setVisible(false) }
    }
    LaunchedEffect(st.loaded) { if (st.loaded) vm.syncService() }
    LaunchedEffect(granted, servicesOn) { locTimedOut = false; delay(8_000); locTimedOut = true }

    // S1: pickup = the tower GPS says I'm at (unless I'm choosing manually)
    LaunchedEffect(st.gpsTower, st.loaded) {
        val t = st.gpsTower
        if (st.loaded && t != null && st.pickup == null && !choosing) vm.setPickup(t)
    }

    val loc = when {
        !granted && asked && !rationale -> LocState.PERMANENTLY_DENIED
        !granted -> LocState.DENIED
        !servicesOn -> LocState.SERVICES_OFF
        st.gpsTower != null -> LocState.OK
        st.lastFix == null && !locTimedOut -> LocState.LOCATING
        else -> LocState.NOT_AT_TOWER
    }
    val fixLocation = {
        when (loc) {
            LocState.PERMANENTLY_DENIED -> runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
            }
            LocState.SERVICES_OFF -> runCatching { ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            else -> runCatching { askLocation() }
        }
        Unit
    }
    val notify = {
        if (Build.VERSION.SDK_INT >= 33 && !graph.notifier.canPost()) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        vm.notifyWaiting()
    }
    val toPanel = { choosing = true }

    BackHandler(enabled = showSchedule || showAccount || showSettings || showEtaInfo || (st.pickup != null && !choosing)) {
        when {
            showEtaInfo -> showEtaInfo = false
            showSettings -> showSettings = false
            showAccount -> showAccount = false
            showSchedule -> showSchedule = false
            else -> choosing = true
        }
    }

    val screen = when {
        !st.loaded -> "panel"
        st.arrived != null -> "arrived"
        st.onBoard -> "onboard"
        showSchedule && st.pickup != null -> "schedule"
        st.pickup == null || choosing -> if (!granted && !asked) "allow" else "panel"
        !u.online && st.waiting == null -> "notRunning"
        else -> "live"
    }
    val actions = LiveActions(
        onBack = toPanel, onProfile = { showAccount = true }, onNotify = notify, onImHere = { vm.imHere() },
        onBoarding = { vm.imBoarding() }, onCancel = { vm.cancelWaiting() }, onSchedule = { showSchedule = true },
        onSettings = { showSettings = true }, onEtaInfo = { showEtaInfo = true },
    )

    Box(Modifier.fillMaxSize()) {
        Crossfade(screen, animationSpec = tween(350), label = "student") { cur ->
            when (cur) {
                "allow" -> AllowLocationScreen(onAllow = askLocation, onNotNow = { vm.prefs.locationAsked = true; permTick++; choosing = true })
                "panel" -> StudentPanelScreen(loc, st.gpsTower, onPick = { vm.setPickup(it); choosing = false },
                    onProfile = { showAccount = true }, onFixLocation = fixLocation)
                "live" -> StudentLiveScreen(u, slideIn = true, a = actions)
                "notRunning" -> NotRunningScreen(u, onBack = toPanel, onProfile = { showAccount = true },
                    onViewSchedule = { showSchedule = true }, onNotify = notify)
                "onboard" -> OnBoardScreen(u, onBack = {}, onProfile = { showAccount = true }, onNotOnBoard = { vm.notOnBoard() })
                "arrived" -> st.arrived?.let { ArrivedScreen(it, onClose = { vm.closeArrived(); choosing = false }) }
                "schedule" -> st.pickup?.let { ScheduleScreen(u.schedule, it, u.now, onBack = { showSchedule = false }) }
            }
        }
        StudentSettingsSheet(showSettings, u.settings, st.destination, onWalkDown = vm::setWalkDown,
            onClass = { m, t -> vm.setClass(m, t) }, onClose = { showSettings = false })
        EtaInfoSheet(showEtaInfo, u.rideSec) { showEtaInfo = false }
        OnboardingCard(screen == "live" && !u.settings.onboardingSeen) { vm.onboardingSeen() }
        if (showAccount) AccountScreen(account, onBack = { showAccount = false }, onReEnroll = { showAccount = false; onReEnroll() }, onSignOut = onSignOut)
    }
}
