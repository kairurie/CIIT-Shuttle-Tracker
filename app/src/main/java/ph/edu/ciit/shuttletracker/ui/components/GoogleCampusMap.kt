package ph.edu.ciit.shuttletracker.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import ph.edu.ciit.shuttletracker.data.LocationProvider
import ph.edu.ciit.shuttletracker.data.ShuttleSim
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.data.TowerGeo
import ph.edu.ciit.shuttletracker.ui.figma.DESIGN_W
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.theme.Brand

private fun TowerGeo.P.ll() = LatLng(lat, lng)

/** Real Google map (used when MAPS_API_KEY is set in local.properties). Same slot as the drawn map. */
@Composable
fun GoogleCampusMap(
    modifier: Modifier,
    from: Tower,
    shuttleProgress: Float?,
    mapHeight: Float,
) {
    val ctx = LocalContext.current
    val sim by ShuttleSim.state.collectAsState()
    val a = TowerGeo.interweave
    val b = TowerGeo.glitch
    val center = LatLng((a.lat + b.lat) / 2, (a.lng + b.lng) / 2)
    val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(center, 17f) }

    // shuttle position: real GPS if the driver is publishing it, otherwise along the line by progress
    val shuttle: LatLng? = when {
        shuttleProgress == null -> null
        sim.lat != null && sim.lng != null -> LatLng(sim.lat!!, sim.lng!!)
        else -> TowerGeo.lerp(TowerGeo.of(from), TowerGeo.of(from.other), shuttleProgress).ll()
    }
    val shuttleState = rememberMarkerState(position = shuttle ?: center)
    if (shuttle != null) shuttleState.position = shuttle

    Box(modifier.figma(0f, 0f, DESIGN_W, mapHeight)) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            properties = MapProperties(isMyLocationEnabled = LocationProvider.hasPermission(ctx)),
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false, compassEnabled = false, myLocationButtonEnabled = false,
                mapToolbarEnabled = false, rotationGesturesEnabled = false, tiltGesturesEnabled = false,
            ),
        ) {
            Polyline(points = listOf(a.ll(), b.ll()), color = Brand.Cyan, width = 14f)
            Marker(state = rememberMarkerState(position = a.ll()), title = "Interweave Tower",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ROSE))
            Marker(state = rememberMarkerState(position = b.ll()), title = "Glitch Tower",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
            if (shuttle != null) {
                Marker(state = shuttleState, title = "Shuttle", zIndex = 2f,
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET))
            }
        }
    }
}
